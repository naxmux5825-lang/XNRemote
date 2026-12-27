package com.xnremote.app.pairing

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SignalingClient(
    private val onEvent: (JSONObject) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private val http = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val handler = Handler(Looper.getMainLooper())
    private var socket: WebSocket? = null
    @Volatile private var closedByUser = false
    private var serverUrl: String? = null
    private var retryCount = 0
    private var reconnectTask: Runnable? = null

    @Synchronized
    fun connect(serverUrl: String) {
        if (!serverUrl.startsWith("wss://")) {
            onStatus("Use a secure wss:// server address.")
            return
        }
        closedByUser = false
        this.serverUrl = serverUrl
        retryCount = 0
        reconnectTask?.let(handler::removeCallbacks)
        reconnectTask = null
        openSocket(serverUrl)
    }

    @Synchronized
    private fun openSocket(url: String) {
        if (closedByUser) return
        socket?.cancel()
        onStatus(if (retryCount == 0) "Connecting to signaling server…" else "Reconnecting to signaling server…")
        val request = Request.Builder().url(url).build()
        val created = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                synchronized(this@SignalingClient) {
                    if (closedByUser || socket !== webSocket) {
                        webSocket.close(1000, "Superseded connection")
                        return
                    }
                    retryCount = 0
                }
                onStatus("Signaling server connected. If the network interrupted your session, create a new pairing code and have the other phone join again.")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== socket) return
                try { onEvent(JSONObject(text)) }
                catch (_: Exception) { onStatus("Received an invalid server message") }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== socket) return
                onStatus("Signaling connection lost: " + (t.message ?: "network error"))
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== socket || closedByUser) return
                onStatus("Signaling disconnected. Attempting to reconnect; the previous pairing may need to be recreated.")
                scheduleReconnect()
            }
        })
        socket = created
    }

    @Synchronized
    private fun scheduleReconnect() {
        if (closedByUser || serverUrl == null || reconnectTask != null) return
        if (retryCount >= MAX_RETRIES) {
            onStatus("Could not reconnect. Check your network and press Connect to try again.")
            return
        }
        val delay = (1000L shl retryCount.coerceAtMost(4)).coerceAtMost(15_000L)
        retryCount++
        val task = Runnable {
            synchronized(this) { reconnectTask = null }
            serverUrl?.let { openSocket(it) }
        }
        reconnectTask = task
        handler.postDelayed(task, delay)
    }

    fun createPairing() = send(JSONObject().put("type", "create_pairing"))
    fun joinPairing(code: String, deviceLabel: String) =
        send(JSONObject().put("type", "join_pairing").put("code", code).put("deviceLabel", deviceLabel))
    fun approve(requestId: String) = send(JSONObject().put("type", "approve_pairing").put("requestId", requestId))
    fun reject(requestId: String) = send(JSONObject().put("type", "reject_pairing").put("requestId", requestId))

    fun sendWebRtc(type: String, payload: JSONObject) {
        require(type == "webrtc_offer" || type == "webrtc_answer" || type == "webrtc_ice")
        send(JSONObject().put("type", type).put("payload", payload))
    }

    fun endSession() = send(JSONObject().put("type", "end_session"))

    private fun send(message: JSONObject) {
        val active = socket
        if (active == null || !active.send(message.toString())) onStatus("Not connected to signaling server")
    }

    @Synchronized
    fun close() {
        closedByUser = true
        reconnectTask?.let(handler::removeCallbacks)
        reconnectTask = null
        socket?.close(1000, "User closed pairing")
        socket = null
        serverUrl = null
        http.dispatcher.executorService.shutdown()
    }

    companion object { private const val MAX_RETRIES = 5 }
}
