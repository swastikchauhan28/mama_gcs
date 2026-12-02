package com.mamadrones.gcs.data.rtk

import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URISyntaxException
import java.util.Base64
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

enum class NtripScheme { HTTPS, HTTP }

enum class NtripRequestProfile { MAMA_GCS, MISSION_PLANNER_1_3_83 }

/** Only fixed, credential-free input guidance may cross from URL parsing into the UI. */
class NtripUrlFormatException(message: String) : IllegalArgumentException(message)

/** Session-only settings. Never log this value: it contains a caster password. */
data class NtripSettings(
    val scheme: NtripScheme, val host: String, val port: Int, val mountpoint: String,
    val username: String, val password: String,
) {
    init {
        require(host.matches(Regex("[A-Za-z0-9][A-Za-z0-9.-]{0,252}")) && !host.endsWith('.') &&
            host.split('.').all { it.isNotEmpty() && it.length <= 63 && !it.startsWith('-') && !it.endsWith('-') })
        require(port in 1..65535)
        require(mountpoint.matches(Regex("[A-Za-z0-9][A-Za-z0-9._~-]{0,127}")))
        require(username.length <= 128 && ':' !in username && username.none(Char::isISOControl))
        require(password.length <= 128 && password.none(Char::isISOControl))
        require((username.isEmpty() && password.isEmpty()) || (username.isNotEmpty() && password.isNotEmpty()))
    }

    val displayTarget: String get() = "${scheme.name.lowercase()}://$host:$port/$mountpoint"
    override fun toString(): String = "NtripSettings($displayTarget, credentials=[redacted])"

    companion object {
        fun parse(raw: String): NtripSettings {
            if (raw.isEmpty()) throw NtripUrlFormatException("Enter the complete NTRIP URL.")
            if (raw.length > 512) throw NtripUrlFormatException("NTRIP URL is too long (maximum 512 characters).")
            if (raw.any { it.isWhitespace() || it.isISOControl() })
                throw NtripUrlFormatException("Remove spaces and line breaks from the NTRIP URL.")
            val uri = try { URI(raw) } catch (_: URISyntaxException) {
                throw NtripUrlFormatException("Check URL punctuation: use http://user:password@host:port/mountpoint.")
            }
            val scheme = when (uri.scheme?.lowercase()) {
                "https" -> NtripScheme.HTTPS
                "http" -> NtripScheme.HTTP
                else -> throw NtripUrlFormatException("Start the NTRIP URL with http:// or https://.")
            }
            if (uri.rawQuery != null || uri.rawFragment != null)
                throw NtripUrlFormatException("Remove query (?) and fragment (#) text from the NTRIP URL.")
            if (uri.host == null) throw hostFormatError(uri.rawAuthority)
            if (uri.port !in 1..65535) throw NtripUrlFormatException("Add a valid caster port after the host, for example :2101.")
            val path = uri.rawPath ?: ""
            if (!path.startsWith('/') || path.length <= 1 || '/' in path.drop(1))
                throw NtripUrlFormatException("Add one mountpoint after the port, for example /MOUNT.")
            val rawUserInfo = uri.rawUserInfo
            if (rawUserInfo != null && ':' !in rawUserInfo)
                throw NtripUrlFormatException("Put credentials before @ as username:password@.")
            val userInfo = uri.userInfo ?: ""
            val separator = userInfo.indexOf(':')
            val username = if (separator >= 0) userInfo.substring(0, separator) else ""
            val password = if (separator >= 0) userInfo.substring(separator + 1) else ""
            return try { NtripSettings(scheme, uri.host, uri.port, path.drop(1), username, password) }
                catch (_: IllegalArgumentException) {
                    throw NtripUrlFormatException("Check host, mountpoint and credential characters in the NTRIP URL.")
                }
        }

        /** Diagnose only the authority's shape; never include entered URL characters in errors. */
        private fun hostFormatError(authority: String?): NtripUrlFormatException {
            if (authority == null) return NtripUrlFormatException("Add a caster host after http:// or https://.")
            if (authority.count { it == '@' } > 1)
                return NtripUrlFormatException("Use one @ before the caster host. If the password contains @, write it as %40.")
            val hostAndPort = authority.substringAfterLast('@')
            val host = hostAndPort.substringBefore(':')
            if (host.isEmpty()) return NtripUrlFormatException("Add the caster host after @.")
            if (host.startsWith('.') || host.endsWith('.') || ".." in host)
                return NtripUrlFormatException("Check the caster host's dots; do not start, end or repeat a dot.")
            if (host.any { it == ',' || it == '_' || it == '[' || it == ']' })
                return NtripUrlFormatException("Check caster host punctuation: use periods in an IPv4 address, not commas or brackets.")
            if (host.all { it.isDigit() || it == '.' }) {
                val octets = host.split('.')
                if (octets.size != 4 || octets.any { octet -> octet.toIntOrNull()?.let { it in 0..255 } != true })
                    return NtripUrlFormatException("Check the four numbers in the caster IPv4 address (each 0–255).")
            }
            return NtripUrlFormatException("Check the caster host after @ (or after http:// without credentials).")
        }
    }
}

/** One operator-started caster stream. Plain HTTP requires an explicit session opt-in. */
class NtripCasterClient(
    private val settings: NtripSettings,
    allowPlainHttp: Boolean,
    private val requestProfile: NtripRequestProfile = NtripRequestProfile.MAMA_GCS,
) : AutoCloseable {
    private val lifecycleLock = Any()
    @Volatile private var closed = false
    @Volatile private var socket: Socket? = null
    @Volatile private var output: OutputStream? = null

    init { require(settings.scheme == NtripScheme.HTTPS || allowPlainHttp) }

    fun open(initialGga: String? = null): InputStream {
        val raw = Socket()
        synchronized(lifecycleLock) {
            if (closed) { raw.close(); throw IOException("NTRIP stopped.") }
            socket = raw // Stop can close a connection that is still establishing.
        }
        try {
            raw.connect(InetSocketAddress(settings.host, settings.port), CONNECT_TIMEOUT_MS)
            raw.soTimeout = READ_TIMEOUT_MS
            val active = if (settings.scheme == NtripScheme.HTTPS) {
                val tls = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(raw, settings.host, settings.port, true) as SSLSocket
                tls.sslParameters = tls.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                synchronized(lifecycleLock) {
                    if (closed) { tls.close(); throw IOException("NTRIP stopped.") }
                    socket = tls
                }
                tls.startHandshake()
                tls
            } else raw
            active.soTimeout = READ_TIMEOUT_MS
            val outgoing = active.getOutputStream()
            synchronized(lifecycleLock) {
                if (closed) throw IOException("NTRIP stopped.")
                output = outgoing
            }
            val auth = if (settings.username.isNotEmpty()) {
                val encoded = Base64.getEncoder().encodeToString(
                    "${settings.username}:${settings.password}".toByteArray(Charsets.UTF_8))
                "Authorization: Basic $encoded\r\n"
            } else ""
            val versionAndAgent = when (requestProfile) {
                NtripRequestProfile.MAMA_GCS ->
                    "User-Agent: NTRIP MamaGCS/0.1\r\n" +
                    "Ntrip-Version: Ntrip/2.0\r\n"
                NtripRequestProfile.MISSION_PLANNER_1_3_83 ->
                    "Ntrip-Version: Ntrip/2.0\r\n" +
                    "User-Agent: NTRIP MissionPlanner/1.0\r\n"
            }
            val request = "GET /${settings.mountpoint} HTTP/1.1\r\n" +
                "Host: ${settings.host}:${settings.port}\r\n" +
                versionAndAgent + auth +
                // Scope this authenticated request to one caster stream, for either profile.
                "Connection: close\r\n\r\n"
            outgoing.write(request.toByteArray(Charsets.US_ASCII))
            outgoing.flush()

            val incoming = BufferedInputStream(active.getInputStream(), 8192)
            val status = readAsciiLine(incoming, 1024)
            val match = Regex("^(HTTP/1\\.[01]|ICY) ([0-9]{3})(?: .*)?$").matchEntire(status)
                ?: throw IOException("Unsupported NTRIP caster response.")
            val code = match.groupValues[2].toInt()
            if (code != 200) throw IOException("NTRIP caster returned HTTP $code.")
            if (match.groupValues[1] == "ICY") {
                if (initialGga != null) sendGga(initialGga)
                return incoming // NTRIP v1 streams directly after its status line.
            }

            var headerBytes = 0
            var chunked = false
            while (true) {
                val line = readAsciiLine(incoming, 1024)
                headerBytes += line.length + 2
                if (headerBytes > MAX_HEADER_BYTES) throw IOException("NTRIP response headers are too large.")
                if (line.isEmpty()) break
                val separator = line.indexOf(':')
                if (separator <= 0) throw IOException("Malformed NTRIP response header.")
                when (line.substring(0, separator).lowercase()) {
                    "transfer-encoding" -> {
                        if (!line.substring(separator + 1).trim().equals("chunked", ignoreCase = true))
                            throw IOException("Unsupported NTRIP transfer encoding.")
                        chunked = true
                    }
                    "content-encoding" -> if (!line.substring(separator + 1).trim().equals("identity", ignoreCase = true))
                        throw IOException("Compressed NTRIP streams are unsupported.")
                    "content-type" -> if (line.substring(separator + 1).contains("sourcetable", ignoreCase = true))
                        throw IOException("Caster returned a sourcetable instead of corrections.")
                }
            }
            if (initialGga != null) sendGga(initialGga)
            return if (chunked) ChunkedNtripInputStream(incoming) else incoming
        } catch (error: Exception) {
            close()
            throw error
        }
    }

    fun sendGga(sentence: String) {
        val active = output ?: throw IOException("NTRIP stream is closed.")
        writeGga(active, sentence)
        active.flush()
    }

    override fun close() {
        val current = synchronized(lifecycleLock) {
            closed = true
            val active = socket
            socket = null
            output = null
            active
        }
        runCatching { current?.close() }
    }

    private fun writeGga(destination: OutputStream, sentence: String) {
        require(sentence.length <= 160 && sentence.startsWith("\$GPGGA,") && sentence.endsWith("\r\n"))
        destination.write(sentence.toByteArray(Charsets.US_ASCII))
    }

    private fun readAsciiLine(input: InputStream, limit: Int): String {
        val bytes = ArrayList<Byte>()
        while (bytes.size <= limit) {
            val value = input.read()
            if (value < 0) throw IOException("NTRIP caster closed the response.")
            if (value == '\n'.code) {
                if (bytes.lastOrNull() == '\r'.code.toByte()) bytes.removeAt(bytes.lastIndex)
                return bytes.toByteArray().toString(Charsets.US_ASCII)
            }
            if (value !in 0x20..0x7e && value != '\r'.code)
                throw IOException("Malformed NTRIP response header.")
            bytes.add(value.toByte())
        }
        throw IOException("NTRIP response line is too long.")
    }

    private inner class ChunkedNtripInputStream(private val input: InputStream) : InputStream() {
        private var remaining = 0
        private var finished = false
        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) == -1) -1 else one[0].toInt() and 0xff
        }
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (offset < 0 || length < 0 || offset > buffer.size - length) throw IndexOutOfBoundsException()
            if (length == 0) return 0
            if (finished) return -1
            if (remaining == 0) {
                val sizeLine = readAsciiLine(input, 64).substringBefore(';')
                remaining = sizeLine.trim().toIntOrNull(16)
                    ?.takeIf { it in 0..MAX_CHUNK_BYTES }
                    ?: throw IOException("Invalid NTRIP chunk size.")
                if (remaining == 0) {
                    var trailerBytes = 0
                    while (true) {
                        val line = readAsciiLine(input, 1024)
                        trailerBytes += line.length + 2
                        if (trailerBytes > MAX_HEADER_BYTES) throw IOException("NTRIP trailers are too large.")
                        if (line.isEmpty()) break
                    }
                    finished = true
                    return -1
                }
            }
            val count = input.read(buffer, offset, minOf(length, remaining))
            if (count < 0) throw IOException("NTRIP chunk ended early.")
            remaining -= count
            if (remaining == 0 && (input.read() != '\r'.code || input.read() != '\n'.code))
                throw IOException("Malformed NTRIP chunk ending.")
            return count
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 3_000
        private const val MAX_HEADER_BYTES = 8_192
        private const val MAX_CHUNK_BYTES = 256 * 1024
    }
}
