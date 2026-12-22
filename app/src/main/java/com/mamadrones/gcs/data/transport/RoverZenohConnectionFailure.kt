package com.mamadrones.gcs.data.transport

/** Both copy threads can end independently; retain their observed order for this session only. */
internal data class RoverTunnelEndSnapshot(val first: String?, val last: String?, val firstAtNs: Long?)

internal class RoverTunnelEndEvents {
    private var first: String? = null
    private var last: String? = null
    private var firstAtNs: Long? = null

    @Synchronized fun record(event: String, atNs: Long = System.nanoTime()) {
        if (first == null) {
            first = event
            firstAtNs = atNs
        }
        last = event
    }

    @Synchronized fun snapshot(): RoverTunnelEndSnapshot = RoverTunnelEndSnapshot(first, last, firstAtNs)
}

/** Only internally generated stage names are eligible for display. Never show an exception message. */
private fun safeTunnelStageCode(stage: String): String {
    val fixed = setOf("waiting", "accepted", "local_peer_verified", "local_peer_rejected",
        "tls_material_ready", "tls_verified", "downlink_eof", "uplink_eof",
        "downlink_rate_limit", "uplink_rate_limit", "not_created")
    if (stage in fixed) return stage
    val parts = stage.split('_', limit = 2)
    val exceptionNames = setOf("SSLHandshakeException", "SSLProtocolException", "SSLException",
        "SSLPeerUnverifiedException", "SocketException", "SocketTimeoutException", "ConnectException",
        "NoRouteToHostException", "UnknownHostException", "EOFException", "IOException",
        "CertificateException", "IllegalArgumentException", "InvalidKeyException", "KeyStoreException",
        "UnrecoverableKeyException", "NoSuchAlgorithmException", "KeyManagementException",
        "SecurityException", "RuntimeException")
    return if (parts.size == 2 && parts[0] in setOf("failed", "downlink", "uplink") &&
        parts[1] in exceptionNames) stage else "unclassified"
}

/** Fixed hints plus a bounded code. Internal tunnel stages can race with native shutdown. */
internal fun roverZenohConnectionFailureMessage(tunnelStage: String): String {
    val hint = when (tunnelStage) {
    "failed_ConnectException" ->
        "Rover port 7447 refused the connection. Check that the protected Zenoh stack is running."
    "failed_NoRouteToHostException", "failed_SocketTimeoutException", "failed_UnknownHostException" ->
        "The phone could not reach rover port 7447. Check both devices are on the rover network."
    "failed_SSLHandshakeException", "failed_SSLPeerUnverifiedException", "failed_CertificateException" ->
        "TLS verification failed. Check the rover server certificate, selected CA and client files."
    "tls_verified", "downlink_eof", "downlink_SocketException", "uplink_SocketException" ->
        "TLS verified, but the Zenoh session did not open. Check the Zenoh account and rover access policy."
    else -> "Secure Zenoh connection failed. Check the rover network, certificate and Zenoh account."
    }
    return "$hint (Code: ${safeTunnelStageCode(tunnelStage)})"
}

/** Metadata only. Event order is observational, not proof of which peer initiated the close. */
internal fun roverZenohTunnelClosedMessage(
    firstEnd: String?, lastEnd: String?, sessionMs: Long,
    outboundBytes: Long, lastOutboundAgeMs: Long?,
): String {
    val firstCode = safeTunnelStageCode(firstEnd ?: "not_created")
    val lastCode = safeTunnelStageCode(lastEnd ?: "not_created")
    val seconds = (sessionMs.coerceIn(0L, 86_400_000L) / 1000L)
    val bytes = outboundBytes.coerceAtLeast(0L)
    val age = lastOutboundAgeMs?.coerceIn(0L, 86_400_000L)?.let { "$it ms ago" } ?: "none"
    return "Secure Zenoh stream ended. First: $firstCode; last: $lastCode. " +
        "Session: $seconds s; outbound: $bytes B; last outbound: $age."
}
