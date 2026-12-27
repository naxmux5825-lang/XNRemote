package com.xnremote.app.pairing

sealed interface PairingState {
    data object Idle : PairingState
    data object Preparing : PairingState
    data class ShowingCode(val code: String, val expiresAtMillis: Long) : PairingState
    data class WaitingForApproval(val peerLabel: String) : PairingState
    data class Connected(val peerLabel: String) : PairingState
    data class Failed(val reason: String) : PairingState
}

/**
 * Backend contract. A production implementation must use authenticated,
 * encrypted signaling and verify approval on BOTH devices.
 */
interface PairingRepository {
    suspend fun createPairingRequest(): PairingState.ShowingCode
    suspend fun joinWithCode(code: String): PairingState.WaitingForApproval
    suspend fun approvePeer(requestId: String): PairingState.Connected
    suspend fun cancel()
}
