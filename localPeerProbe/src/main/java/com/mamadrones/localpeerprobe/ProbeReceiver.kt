package com.mamadrones.localpeerprobe

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.net.LocalServerSocket
import android.util.Log
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

/** Separate-UID synthetic attacker. The address and payload are fixed to loopback/test bytes. */
class ProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val port = intent.getIntExtra("port", -1)
        val socketPath = intent.getStringExtra("socket_path")
        val abstractName = intent.getStringExtra("abstract_name")
        if (socketPath == null && abstractName == null && port !in 1..65535) return
        if (socketPath != null && (socketPath.length > 100 ||
            !socketPath.startsWith("/data/user/0/com.mamadrones.gcs/cache/") ||
            !socketPath.endsWith(".sock"))) return
        if (abstractName != null && (abstractName.length > 80 ||
            !abstractName.startsWith("mama-gcs-probe-"))) return
        val pending = goAsync()
        thread(name = "other-uid-loopback-probe") {
            try {
                if (abstractName != null) {
                    Log.i("LocalPeerProbe", "abstract attempt")
                    LocalSocket().use { socket ->
                        socket.connect(LocalSocketAddress(abstractName, LocalSocketAddress.Namespace.ABSTRACT))
                        Log.i("LocalPeerProbe", "abstract connected")
                        socket.outputStream.write("SYNTHETIC_OTHER_UID\n".toByteArray(Charsets.US_ASCII))
                    }
                } else if (socketPath == null) {
                    Log.i("LocalPeerProbe", "tcp attempt")
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress("127.0.0.1", port), 1_500)
                        Log.i("LocalPeerProbe", "connected")
                        socket.getOutputStream().write("SYNTHETIC_OTHER_UID\n".toByteArray(Charsets.US_ASCII))
                        socket.getOutputStream().flush()
                        Log.i("LocalPeerProbe", "marker written")
                        Thread.sleep(750)
                    }
                } else {
                    // Positive control: this UID must be able to use its own filesystem sockets.
                    val ownPath = File.createTempFile("peer-", ".sock", context.cacheDir)
                    check(ownPath.delete())
                    try {
                        LocalSocket().use { bound ->
                            bound.bind(LocalSocketAddress(ownPath.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM))
                            LocalServerSocket(bound.fileDescriptor).use { ownServer ->
                                LocalSocket().use { ownClient ->
                                    ownClient.connect(LocalSocketAddress(ownPath.absolutePath,
                                        LocalSocketAddress.Namespace.FILESYSTEM))
                                    ownServer.accept().close()
                                }
                            }
                        }
                        Log.i("LocalPeerProbe", "self filesystem connected")
                    } finally {
                        ownPath.delete()
                    }
                    Log.i("LocalPeerProbe", "filesystem attempt")
                    LocalSocket().use { socket ->
                        socket.connect(LocalSocketAddress(socketPath, LocalSocketAddress.Namespace.FILESYSTEM))
                        Log.i("LocalPeerProbe", "target filesystem connected")
                        socket.outputStream.write("SYNTHETIC_OTHER_UID\n".toByteArray(Charsets.US_ASCII))
                        socket.outputStream.flush()
                    }
                }
            } catch (failure: Exception) {
                val details = generateSequence(failure as Throwable?) { it.cause }
                    .mapNotNull { it.message }.joinToString(" ")
                val reason = when {
                    details.contains("Permission denied", ignoreCase = true) || details.contains("EACCES") ->
                        "permission denied"
                    details.contains("No such file", ignoreCase = true) || details.contains("ENOENT") ->
                        "socket not found"
                    else -> failure.javaClass.simpleName
                }
                Log.i("LocalPeerProbe", "failed: $reason")
                // The instrumentation side checks what, if anything, crossed the tunnel.
            } finally {
                pending.finish()
            }
        }
    }

    companion object { const val ACTION = "com.mamadrones.localpeerprobe.CONNECT" }
}
