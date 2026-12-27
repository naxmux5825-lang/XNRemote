package com.xnremote.app.pairing

import java.security.SecureRandom

/**
 * Creates a short-lived display code for a future server-mediated pairing flow.
 * This code is NOT authentication by itself and must never authorize a session
 * without server-side verification, rate limiting, expiry, and device approval.
 */
object PairingCode {
    private val random = SecureRandom()

    fun generate(): String {
        val value = random.nextInt(1_000_000)
        return value.toString().padStart(6, '0')
    }
}
