package com.mamadrones.gcs.data.mavlink

/** Abstract simulator claims, not decoded RC channels or a deployed Jetson protocol. */
internal enum class SimAuthorityOwner { RC, APP, UNKNOWN }

internal enum class SimAuthorityState {
    UNVERIFIED, RC_MONITORING, HANDOVER_PENDING, APP_CONTROL, REVOKED, LINK_LOST,
}

/** Timestamps share the caller's monotonic clock. A source label is not authentication. */
internal data class SimAuthorityClaim(
    val source: String,
    val owner: SimAuthorityOwner,
    val handoverToken: Long,
    val observedAtMs: Long,
)

/**
 * Test-only authority contract around the Phase 296 controller. The gate never selects a real
 * transport: one accepted claim stream, one pending handover, and one active app lease at most.
 */
internal class SimulatorAuthorityGate(
    private val control: SimulatorRoverControl,
    private val expectedSource: String,
    private val authorityMaxAgeMs: Long = 2_000,
    private val handoverTimeoutMs: Long = 1_500,
) {
    init {
        require(expectedSource.isNotBlank())
        require(authorityMaxAgeMs > 0 && handoverTimeoutMs > 0)
    }

    var state = SimAuthorityState.UNVERIFIED
        private set
    val controlStatus: SimControlStatus get() = control.status

    private data class Pending(val lease: Long, val token: Long, val requestedAtMs: Long)
    private var pending: Pending? = null
    private var activeLease: Long? = null
    private var activeToken: Long? = null
    private var lastClaimAtMs: Long? = null
    private var lastOwner = SimAuthorityOwner.UNKNOWN
    private var nextToken = 1L

    /** Telemetry is observed regardless of RC/app ownership; this gate only restricts commands. */
    fun observeHeartbeat(value: MavlinkMessage.Heartbeat, nowMs: Long) {
        control.observeHeartbeat(value, nowMs)
    }

    fun observeAck(sourceSystem: Int, sourceComponent: Int, command: Int, result: Int, nowMs: Long) {
        control.observeAck(sourceSystem, sourceComponent, command, result, nowMs)
    }

    fun observeAuthority(claim: SimAuthorityClaim, nowMs: Long) {
        if (state == SimAuthorityState.LINK_LOST) return
        // An arriving claim cannot retrospectively bridge a period without authority evidence.
        tick(nowMs)
        if (claim.source != expectedSource ||
            claim.observedAtMs < 0 || nowMs < claim.observedAtMs ||
            nowMs - claim.observedAtMs > authorityMaxAgeMs ||
            lastClaimAtMs?.let { claim.observedAtMs <= it } == true) return
        lastClaimAtMs = claim.observedAtMs
        lastOwner = claim.owner
        when (state) {
            SimAuthorityState.APP_CONTROL -> {
                if (claim.owner != SimAuthorityOwner.APP || claim.handoverToken != activeToken)
                    revoke(nowMs)
            }
            SimAuthorityState.HANDOVER_PENDING -> {
                val request = pending ?: return
                when {
                    claim.owner == SimAuthorityOwner.RC -> Unit
                    claim.owner == SimAuthorityOwner.APP && claim.handoverToken == request.token &&
                        claim.observedAtMs >= request.requestedAtMs &&
                        nowMs - request.requestedAtMs <= handoverTimeoutMs &&
                        control.acquire(request.lease, nowMs) -> {
                        activeLease = request.lease
                        activeToken = request.token
                        pending = null
                        state = SimAuthorityState.APP_CONTROL
                    }
                    else -> {
                        pending = null
                        state = SimAuthorityState.UNVERIFIED
                    }
                }
            }
            SimAuthorityState.REVOKED -> if (claim.owner == SimAuthorityOwner.RC)
                state = SimAuthorityState.RC_MONITORING
            else -> state = if (claim.owner == SimAuthorityOwner.RC)
                SimAuthorityState.RC_MONITORING else SimAuthorityState.UNVERIFIED
        }
    }

    /** This issues no command. The simulated authority must echo this one-use token. */
    fun beginHandover(lease: Long, nowMs: Long): Long? {
        tick(nowMs)
        if (lease <= 0 || state != SimAuthorityState.RC_MONITORING ||
            lastOwner != SimAuthorityOwner.RC || !freshAuthority(nowMs) ||
            control.status !in setOf(SimControlStatus.READY, SimControlStatus.STOP_CONFIRMED) ||
            nextToken == Long.MAX_VALUE) return null
        val token = nextToken++
        pending = Pending(lease, token, nowMs)
        state = SimAuthorityState.HANDOVER_PENDING
        return token
    }

    fun requestGuided(lease: Long, nowMs: Long): Boolean {
        tick(nowMs)
        return state == SimAuthorityState.APP_CONTROL && activeLease == lease &&
            lastOwner == SimAuthorityOwner.APP && freshAuthority(nowMs) &&
            control.requestGuided(lease, nowMs)
    }

    fun releaseApp(lease: Long, nowMs: Long): Boolean {
        if (state != SimAuthorityState.APP_CONTROL || activeLease != lease) return false
        revoke(nowMs)
        return true
    }

    fun background(nowMs: Long) {
        if (state == SimAuthorityState.LINK_LOST) return
        if (activeLease != null) revoke(nowMs)
        else {
            pending = null
            state = SimAuthorityState.UNVERIFIED
        }
    }

    /** A closed socket cannot deliver HOLD; a new gate/session is required to recover. */
    fun connectionClosed() {
        control.connectionClosed()
        pending = null
        activeLease = null
        activeToken = null
        lastClaimAtMs = null
        lastOwner = SimAuthorityOwner.UNKNOWN
        state = SimAuthorityState.LINK_LOST
    }

    fun tick(nowMs: Long) {
        control.tick(nowMs)
        if (state == SimAuthorityState.APP_CONTROL) {
            when {
                control.status == SimControlStatus.LINK_LOST -> {
                    activeLease = null
                    activeToken = null
                    state = SimAuthorityState.LINK_LOST
                }
                control.status in setOf(SimControlStatus.STOP_PENDING, SimControlStatus.STOP_UNCONFIRMED) -> {
                    activeLease = null
                    activeToken = null
                    state = SimAuthorityState.REVOKED
                }
                !freshAuthority(nowMs) -> revoke(nowMs)
            }
        }
        val request = pending
        if (state == SimAuthorityState.HANDOVER_PENDING && request != null &&
            nowMs >= request.requestedAtMs && nowMs - request.requestedAtMs > handoverTimeoutMs) {
            pending = null
            state = if (lastOwner == SimAuthorityOwner.RC && freshAuthority(nowMs))
                SimAuthorityState.RC_MONITORING else SimAuthorityState.UNVERIFIED
        }
        if (state == SimAuthorityState.RC_MONITORING && !freshAuthority(nowMs))
            state = SimAuthorityState.UNVERIFIED
    }

    private fun freshAuthority(nowMs: Long): Boolean = lastClaimAtMs?.let { at ->
        nowMs >= at && nowMs - at <= authorityMaxAgeMs
    } == true

    private fun revoke(nowMs: Long) {
        val lease = activeLease
        activeLease = null
        activeToken = null
        pending = null
        state = SimAuthorityState.REVOKED
        if (lease != null) control.release(lease, nowMs)
    }
}
