package com.mamadrones.gcs.data.rtk

/** Session-only evidence. Rates count RTCM bytes, excluding MAVLink transport overhead. */
data class NtripStreamSnapshot(
    val casterBitsPerSecond: Long = 0,
    val forwardedBitsPerSecond: Long = 0,
    val validatedFrames: Long = 0,
    val forwardedFrames: Long = 0,
    val typeCounts: Map<Int, Long> = emptyMap(),
    val otherTypeFrames: Long = 0,
    val baseStationId: Int? = null,
    val observedGroups: Set<RtcmSignalGroup> = emptySet(),
    val casterBytesTotal: Long = 0,
    val connectedAtElapsedMillis: Long? = null,
    val firstCasterByteDelayMillis: Long? = null,
    val endedAfterConnectMillis: Long? = null,
    val sessionEnded: Boolean = false,
) {
    fun observed(group: RtcmSignalGroup): Boolean = if (group == RtcmSignalGroup.BASE)
        baseStationId != null else group in observedGroups || typeCounts.keys.any(group::includes)

    /** Preserve elapsed timing after a manual stop without retaining caster data or credentials. */
    fun ended(nowMillis: Long): NtripStreamSnapshot = if (sessionEnded) this else copy(
        sessionEnded = true,
        endedAfterConnectMillis = connectedAtElapsedMillis?.let { (nowMillis - it).coerceAtLeast(0) },
    )
}

/** A type group is evidence about message content, not Cube acceptance or GNSS lock. */
enum class RtcmSignalGroup(val label: String) {
    BASE("Base"), GPS("GPS"), GLONASS("GLONASS"), GALILEO("Galileo"), BEIDOU("BeiDou");

    fun includes(type: Int): Boolean = when (this) {
        BASE -> type == 1005 || type == 1006
        GPS -> type in 1001..1004 || type in 1071..1077
        GLONASS -> type in 1009..1012 || type in 1081..1087
        GALILEO -> type in 1091..1097
        BEIDOU -> type in 1121..1127
    }
}

/** Fixed five-second buckets and at most 32 type entries bound memory even on a hostile caster. */
class NtripStreamStatus(private val startedAtMillis: Long) {
    private val bucketSeconds = LongArray(5) { Long.MIN_VALUE }
    private val inputBytes = LongArray(5)
    private val outputBytes = LongArray(5)
    private val types = linkedMapOf<Int, Long>()
    private var validated = 0L
    private var forwarded = 0L
    private var otherTypes = 0L
    private var stationId: Int? = null
    private val groups = mutableSetOf<RtcmSignalGroup>()
    private var connectedAtMillis: Long? = null
    private var firstInputAtMillis: Long? = null
    private var casterBytesTotal = 0L

    /** Called only after the caster's success response has been accepted. */
    fun recordConnected(nowMillis: Long) {
        if (connectedAtMillis == null) connectedAtMillis = nowMillis.coerceAtLeast(startedAtMillis)
    }

    fun recordInput(bytes: Int, nowMillis: Long) {
        require(bytes >= 0)
        if (bytes > 0) {
            if (firstInputAtMillis == null) firstInputAtMillis = nowMillis.coerceAtLeast(startedAtMillis)
            casterBytesTotal = if (casterBytesTotal > Long.MAX_VALUE - bytes) Long.MAX_VALUE
                else casterBytesTotal + bytes
        }
        inputBytes[bucket(nowMillis)] += bytes
    }

    fun recordValidated(frame: Rtcm3Frame) {
        validated++
        val type = frame.messageType ?: return
        RtcmSignalGroup.entries.forEach { group ->
            if (group != RtcmSignalGroup.BASE && group.includes(type)) groups += group
        }
        if (type !in types && types.size == MAX_TYPES) otherTypes++
        else types[type] = (types[type] ?: 0L) + 1L
        if (type == 1005 || type == 1006) stationId = frame.stationId
    }

    fun recordForwarded(frame: Rtcm3Frame, nowMillis: Long) {
        forwarded++
        outputBytes[bucket(nowMillis)] += frame.sizeBytes
    }

    fun snapshot(nowMillis: Long): NtripStreamSnapshot {
        val current = (nowMillis.coerceAtLeast(startedAtMillis)) / 1_000L
        val seconds = ((nowMillis.coerceAtLeast(startedAtMillis) - startedAtMillis) / 1_000L + 1L)
            .coerceIn(1L, 5L)
        var incoming = 0L
        var outgoing = 0L
        for (index in bucketSeconds.indices) {
            if (bucketSeconds[index] in (current - 4L)..current) {
                incoming += inputBytes[index]
                outgoing += outputBytes[index]
            }
        }
        return NtripStreamSnapshot(
            casterBitsPerSecond = incoming * 8L / seconds,
            forwardedBitsPerSecond = outgoing * 8L / seconds,
            validatedFrames = validated,
            forwardedFrames = forwarded,
            typeCounts = types.toSortedMap(),
            otherTypeFrames = otherTypes,
            baseStationId = stationId,
            observedGroups = groups.toSet(),
            casterBytesTotal = casterBytesTotal,
            connectedAtElapsedMillis = connectedAtMillis,
            firstCasterByteDelayMillis = firstInputAtMillis?.let { first ->
                connectedAtMillis?.let { connected -> (first - connected).coerceAtLeast(0) }
            },
        )
    }

    private fun bucket(nowMillis: Long): Int {
        val second = nowMillis.coerceAtLeast(startedAtMillis) / 1_000L
        val index = (second % bucketSeconds.size).toInt()
        if (bucketSeconds[index] != second) {
            bucketSeconds[index] = second
            inputBytes[index] = 0
            outputBytes[index] = 0
        }
        return index
    }

    companion object { private const val MAX_TYPES = 32 }
}
