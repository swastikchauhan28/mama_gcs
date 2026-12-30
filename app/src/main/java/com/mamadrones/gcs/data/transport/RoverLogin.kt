package com.mamadrones.gcs.data.transport

import java.util.Base64

/** What the operator would otherwise type before each use. Empty means not saved. Never log or show it. */
internal data class RoverLogin(
    val host: String = "",
    val account: String = "",
    val password: String = "",
    /** The rover command token. */
    val token: String = "",
    /** The whole NTRIP address, which can hold the caster's account and password. */
    val casterUrl: String = "",
) {
    val hasAccount: Boolean get() = account.isNotBlank() && password.isNotEmpty()

    fun encode(): String = (listOf(VERSION) + listOf(host, account, password, token, casterUrl)
        .map { Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8)) }).joinToString("\n")

    override fun toString(): String = "RoverLogin(redacted)"

    companion object {
        private const val VERSION = "1"

        /** Rejects anything this version did not write, so that damaged data is typed again, not half used. */
        fun decode(text: String): RoverLogin {
            val lines = text.split('\n')
            require(lines.size == 6 && lines[0] == VERSION) { "Unknown saved login format" }
            val (host, account, password, token, casterUrl) =
                lines.drop(1).map { String(Base64.getDecoder().decode(it), Charsets.UTF_8) }
            require(host.isEmpty() || roverBridgeLocalHost(host)) { "Saved rover address is not local" }
            require(token.isEmpty() || validRoverToken(token)) { "Saved token is not valid" }
            return RoverLogin(host, account, password, token, casterUrl)
        }
    }
}
