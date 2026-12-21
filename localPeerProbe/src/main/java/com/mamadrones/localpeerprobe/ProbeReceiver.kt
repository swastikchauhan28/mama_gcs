package com.mamadrones.localpeerprobe

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

/** Separate-UID synthetic attacker. The address and payload are fixed to loopback/test bytes. */
class ProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val port = intent.getIntExtra("port", -1)
        if (port !in 1..65535) return
        val pending = goAsync()
        thread(name = "other-uid-loopback-probe") {
            try {
                Log.i("LocalPeerProbe", "attempt")
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 1_500)
                    Log.i("LocalPeerProbe", "connected")
                    socket.getOutputStream().write("SYNTHETIC_OTHER_UID\n".toByteArray(Charsets.US_ASCII))
                    socket.getOutputStream().flush()
                    Log.i("LocalPeerProbe", "marker written")
                    Thread.sleep(750)
                }
            } catch (failure: Exception) {
                Log.i("LocalPeerProbe", "failed: ${failure.javaClass.simpleName}")
                // The instrumentation side checks what, if anything, crossed the tunnel.
            } finally {
                pending.finish()
            }
        }
    }

    companion object { const val ACTION = "com.mamadrones.localpeerprobe.CONNECT" }
}
