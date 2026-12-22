package com.mamadrones.gcs.data.transport

/** One app process may open one rover receive path at a time. No transport is opened here. */
internal object RoverReceiveLinkGate {
    enum class Kind { T12_BLUETOOTH, SECURE_ZENOH }

    private var holder: Pair<String, Kind>? = null

    @Synchronized
    fun tryAcquire(id: String, kind: Kind): Boolean {
        if (holder != null) return false
        holder = id to kind
        return true
    }

    @Synchronized
    fun release(id: String) {
        if (holder?.first == id) holder = null
    }

    @Synchronized
    fun activeKind(): Kind? = holder?.second
}
