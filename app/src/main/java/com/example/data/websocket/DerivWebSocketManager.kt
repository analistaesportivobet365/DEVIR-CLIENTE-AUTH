package com.example.data.websocket

import android.util.Log
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class LiveTick(
    val symbol: String,
    val quote: Double,
    val epoch: Long
)

data class ProposalResult(
    val proposalId: String,
    val askPrice: Double,
    val payout: Double,
    val longcode: String
)

data class BuyResult(
    val contractId: Long,
    val balanceAfter: Double
)

data class ContractUpdate(
    val contractId: Long,
    val status: String, // won, lost, open
    val profit: Double,
    val isSold: Boolean,
    val entrySpot: Double?,
    val exitSpot: Double?,
    val payout: Double?
)

class DerivWebSocketManager {
    private val client = OkHttpClient()
    private var webSocket: WebSocket? = null

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    private val _balanceFlow = MutableStateFlow<Pair<Double, String>?>(null) // Balance, Currency
    val balanceFlow: StateFlow<Pair<Double, String>?> = _balanceFlow

    private val _liveTickFlow = MutableSharedFlow<LiveTick>(
        replay = 1,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val liveTickFlow: SharedFlow<LiveTick> = _liveTickFlow

    private val _proposalFlow = MutableSharedFlow<ProposalResult>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val proposalFlow: SharedFlow<ProposalResult> = _proposalFlow

    private val _buyFlow = MutableSharedFlow<BuyResult>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val buyFlow: SharedFlow<BuyResult> = _buyFlow

    private val _contractFlow = MutableSharedFlow<ContractUpdate>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val contractFlow: SharedFlow<ContractUpdate> = _contractFlow

    private val _errorFlow = MutableSharedFlow<String>(
        replay = 1,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val errorFlow: SharedFlow<String> = _errorFlow

    fun connect(url: String) {
        disconnect()
        _connectionState.value = ConnectionState.CONNECTING
        Log.d("DerivWS", "Connecting to $url")

        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d("DerivWS", "WebSocket opened!")
                _connectionState.value = ConnectionState.CONNECTED
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.d("DerivWS", "WS Message: $text")
                try {
                    val json = JSONObject(text)
                    val msgType = json.optString("msg_type")

                    // Handle errors emitted by Deriv API
                    if (json.has("error")) {
                        val errObj = json.getJSONObject("error")
                        val errMsg = errObj.optString("message", "Unknown error")
                        Log.e("DerivWS", "API Error: $errMsg")
                        _errorFlow.tryEmit(errMsg)
                        return
                    }

                    when (msgType) {
                        "balance" -> {
                            val balanceObj = json.getJSONObject("balance")
                            val bal = balanceObj.getDouble("balance")
                            val cur = balanceObj.getString("currency")
                            _balanceFlow.value = Pair(bal, cur)
                        }
                        "tick" -> {
                            val tickObj = json.getJSONObject("tick")
                            val symbol = tickObj.getString("symbol")
                            val quote = tickObj.getDouble("quote")
                            val epoch = tickObj.getLong("epoch")
                            _liveTickFlow.tryEmit(LiveTick(symbol, quote, epoch))
                        }
                        "proposal" -> {
                            val proposalObj = json.getJSONObject("proposal")
                            val id = proposalObj.getString("id")
                            val askPrice = proposalObj.getDouble("ask_price")
                            val payout = proposalObj.getDouble("payout")
                            val longcode = proposalObj.optString("longcode", "")
                            _proposalFlow.tryEmit(ProposalResult(id, askPrice, payout, longcode))
                        }
                        "buy" -> {
                            val buyObj = json.getJSONObject("buy")
                            val contractId = buyObj.getLong("contract_id")
                            val balanceAfter = buyObj.getDouble("balance_after")
                            _buyFlow.tryEmit(BuyResult(contractId, balanceAfter))
                        }
                        "proposal_open_contract" -> {
                            val pocObj = json.optJSONObject("proposal_open_contract")
                            if (pocObj != null && pocObj.has("contract_id")) {
                                val contractId = pocObj.getLong("contract_id")
                                val status = pocObj.optString("status", "open")
                                val profit = pocObj.optDouble("profit", 0.0)
                                val isSold = pocObj.optInt("is_sold", 0) == 1
                                val entrySpot = if (pocObj.has("entry_spot")) pocObj.optDouble("entry_spot") else null
                                val exitSpot = if (pocObj.has("exit_spot")) pocObj.optDouble("exit_spot") else null
                                val payout = if (pocObj.has("payout")) pocObj.optDouble("payout") else null
                                _contractFlow.tryEmit(ContractUpdate(contractId, status, profit, isSold, entrySpot, exitSpot, payout))
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("DerivWS", "Error parsing msg", e)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e("DerivWS", "WS Failure", t)
                _connectionState.value = ConnectionState.ERROR
                _errorFlow.tryEmit(t.localizedMessage ?: "WebSocket connection closed")
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("DerivWS", "WS Closing code=$code reason=$reason")
                _connectionState.value = ConnectionState.DISCONNECTED
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("DerivWS", "WS Closed")
                _connectionState.value = ConnectionState.DISCONNECTED
            }
        })
    }

    fun disconnect() {
        webSocket?.close(1000, "User logout")
        webSocket = null
        _connectionState.value = ConnectionState.DISCONNECTED
        _balanceFlow.value = null
    }

    fun send(message: String) {
        Log.d("DerivWS", "WS Send: $message")
        webSocket?.send(message)
    }

    fun subscribeBalance() {
        val req = JSONObject().apply {
            put("balance", 1)
            put("subscribe", 1)
            put("req_id", 2)
        }
        send(req.toString())
    }

    fun subscribeTicks(symbol: String) {
        val req = JSONObject().apply {
            put("ticks", symbol)
            put("subscribe", 1)
            put("req_id", 1)
        }
        send(req.toString())
    }

    fun requestProposal(
        symbol: String,
        contractType: String,
        amount: Double,
        duration: Int,
        durationUnit: String
    ) {
        val req = JSONObject().apply {
            put("proposal", 1)
            put("amount", amount)
            put("basis", "stake")
            put("contract_type", contractType)
            put("currency", "USD")
            put("duration", duration)
            put("duration_unit", durationUnit)
            put("underlying_symbol", symbol)
            put("req_id", 3)
        }
        send(req.toString())
    }

    fun buyContract(proposalId: String, price: Double) {
        val req = JSONObject().apply {
            put("buy", proposalId)
            put("price", price)
            put("req_id", 4)
        }
        send(req.toString())
    }

    fun buyContractDirect(
        symbol: String,
        contractType: String,
        amount: Double,
        duration: Int,
        durationUnit: String
    ) {
        val req = JSONObject().apply {
            put("buy", "1")
            put("price", amount)
            put("req_id", 4)
            put("parameters", JSONObject().apply {
                put("amount", amount)
                put("basis", "stake")
                put("contract_type", contractType)
                put("currency", "USD")
                put("duration", duration)
                put("duration_unit", durationUnit)
                put("underlying_symbol", symbol)
            })
        }
        send(req.toString())
    }

    fun subscribeProposalOpenContract() {
        val req = JSONObject().apply {
            put("proposal_open_contract", 1)
            put("subscribe", 1)
            put("req_id", 5)
        }
        send(req.toString())
    }
}
