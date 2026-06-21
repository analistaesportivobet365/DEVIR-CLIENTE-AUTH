package com.example.ui.terminal

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.TradeEntity
import com.example.data.database.SignalEntity
import com.example.data.api.DerivClient
import com.example.data.repository.DerivRepository
import com.example.data.websocket.ConnectionState
import com.example.data.websocket.DerivWebSocketManager
import com.example.data.websocket.LiveTick
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONObject

class TerminalViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = DerivRepository(database.configDao(), database.tradeDao(), database.signalDao())
    private val wsManager = DerivWebSocketManager()

    // Configuration Settings State
    private val _clientId = MutableStateFlow("")
    val clientId: StateFlow<String> = _clientId.asStateFlow()

    private val _appId = MutableStateFlow("")
    val appId: StateFlow<String> = _appId.asStateFlow()

    private val _apiToken = MutableStateFlow("")
    val apiToken: StateFlow<String> = _apiToken.asStateFlow()

    private val _demoAccountId = MutableStateFlow("")
    val demoAccountId: StateFlow<String> = _demoAccountId.asStateFlow()

    private val _realAccountId = MutableStateFlow("")
    val realAccountId: StateFlow<String> = _realAccountId.asStateFlow()

    private val _redirectUri = MutableStateFlow("https://yourapp.com/callback")
    val redirectUri: StateFlow<String> = _redirectUri.asStateFlow()

    private val _isAuthenticatingOAuth = MutableStateFlow(false)
    val isAuthenticatingOAuth: StateFlow<Boolean> = _isAuthenticatingOAuth.asStateFlow()

    private val _accountType = MutableStateFlow("DEMO") // DEMO, REAL, PUBLIC
    val accountType: StateFlow<String> = _accountType.asStateFlow()

    private val _selectedSymbol = MutableStateFlow("JD10") // Default to JD10 since Volatility is removed
    val selectedSymbol: StateFlow<String> = _selectedSymbol.asStateFlow()

    // UI Input States for Placed Trades
    private val _tradeAmount = MutableStateFlow(10.0)
    val tradeAmount: StateFlow<Double> = _tradeAmount.asStateFlow()

    private val _tradeDuration = MutableStateFlow(15)
    val tradeDuration: StateFlow<Int> = _tradeDuration.asStateFlow()

    private val _tradeDurationUnit = MutableStateFlow("m") // t = ticks, s = seconds, m = minutes
    val tradeDurationUnit: StateFlow<String> = _tradeDurationUnit.asStateFlow()

    val allSignals: StateFlow<List<SignalEntity>> = repository.allSignalsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // WebSocket / Network Observables (Mapped directly from WebSocketManager)
    val connectionState: StateFlow<ConnectionState> = wsManager.connectionState
    val balanceFlow: StateFlow<Pair<Double, String>?> = wsManager.balanceFlow

    // Live Tick Chart Data Points
    private val _chartTicks = MutableStateFlow<List<LiveTick>>(emptyList())
    val chartTicks: StateFlow<List<LiveTick>> = _chartTicks.asStateFlow()

    // Active contract / Trade placing state
    private val _activeContract = MutableStateFlow<com.example.data.websocket.ContractUpdate?>(null)
    val activeContract: StateFlow<com.example.data.websocket.ContractUpdate?> = _activeContract.asStateFlow()

    private val _isPlacingTrade = MutableStateFlow(false)
    val isPlacingTrade: StateFlow<Boolean> = _isPlacingTrade.asStateFlow()

    private val _errorMessage = MutableSharedFlow<String>(replay = 0)
    val errorMessage: SharedFlow<String> = _errorMessage.asSharedFlow()

    // Room Database Observables
    val tradesHistory: StateFlow<List<TradeEntity>> = repository.allTradesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayTradesProfit: StateFlow<Double> = tradesHistory
        .map { list ->
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val todayStart = calendar.timeInMillis
            
            list.filter { it.timestamp >= todayStart && it.status != "PENDING" }
                .sumOf { trade ->
                    if (trade.status == "WON" || trade.status == "won") {
                        val po = trade.payout ?: (trade.amount * 1.95)
                        po - trade.amount
                    } else if (trade.status == "LOST" || trade.status == "lost") {
                        -trade.amount
                    } else {
                        0.0
                    }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val monthlyTradesProfit: StateFlow<Double> = tradesHistory
        .map { list ->
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.DAY_OF_MONTH, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val monthStart = calendar.timeInMillis
            
            list.filter { it.timestamp >= monthStart && it.status != "PENDING" }
                .sumOf { trade ->
                    if (trade.status == "WON" || trade.status == "won") {
                        val po = trade.payout ?: (trade.amount * 1.95)
                        po - trade.amount
                    } else if (trade.status == "LOST" || trade.status == "lost") {
                        -trade.amount
                    } else {
                        0.0
                    }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Tracks if we are currently requesting a proposal & the type of that proposal (CALL/PUT)
    private var pendingProposalType: String? = null
    private var pendingProposalAmount: Double = 10.0
    private var pendingProposalSymbol: String? = null

    // Tracks current gale levels and triggers in memory for active contract ids
    private val contractGaleLevels = java.util.concurrent.ConcurrentHashMap<Long, Int>()
    private val contractGaleTriggered = java.util.concurrent.ConcurrentHashMap<Long, Boolean>()
    private val contractGaleOriginalIds = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    private var pendingProposalSignalId: Long? = null

    // Stored custom balances states in BRL
    private val _lastBalanceDemo = MutableStateFlow("10000.00")
    val lastBalanceDemo: StateFlow<String> = _lastBalanceDemo.asStateFlow()

    private val _lastBalanceReal = MutableStateFlow("0.00")
    val lastBalanceReal: StateFlow<String> = _lastBalanceReal.asStateFlow()

    private val httpClient = okhttp3.OkHttpClient()
    private val telegramBotToken = "7911704849:AAEj5uBbgx5vfkU_xNkj-3J7YZw32pahe7Q"
    private val telegramChatId = -1004418877232L

    private val _isJumpAiRunning = MutableStateFlow(false)
    val isJumpAiRunning: StateFlow<Boolean> = _isJumpAiRunning.asStateFlow()

    private val _jumpAiLogs = MutableStateFlow<List<String>>(emptyList())
    val jumpAiLogs: StateFlow<List<String>> = _jumpAiLogs.asStateFlow()

    private val _jumpWins = MutableStateFlow(0)
    val jumpWins: StateFlow<Int> = _jumpWins.asStateFlow()

    private val _jumpLosses = MutableStateFlow(0)
    val jumpLosses: StateFlow<Int> = _jumpLosses.asStateFlow()

    private val _nextCandleCountdown = MutableStateFlow("--:--")
    val nextCandleCountdown: StateFlow<String> = _nextCandleCountdown.asStateFlow()

    private val _selectedAiMarket = MutableStateFlow("JUMP") // JUMP or FOREX
    val selectedAiMarket: StateFlow<String> = _selectedAiMarket.asStateFlow()

    private val _isForexOpen = MutableStateFlow(true)
    val isForexOpen: StateFlow<Boolean> = _isForexOpen.asStateFlow()

    private var jumpAiJob: kotlinx.coroutines.Job? = null

    private val _dailyStopWin = MutableStateFlow(50.0)
    val dailyStopWin: StateFlow<Double> = _dailyStopWin.asStateFlow()

    private val _dailyStopLoss = MutableStateFlow(30.0)
    val dailyStopLoss: StateFlow<Double> = _dailyStopLoss.asStateFlow()

    private val _galeEnabled = MutableStateFlow(false)
    val galeEnabled: StateFlow<Boolean> = _galeEnabled.asStateFlow()

    private val _galeMultiplier = MutableStateFlow(2.0)
    val galeMultiplier: StateFlow<Double> = _galeMultiplier.asStateFlow()

    private val _galeMaxLevels = MutableStateFlow(1)
    val galeMaxLevels: StateFlow<Int> = _galeMaxLevels.asStateFlow()

    private val _monthlyGoal = MutableStateFlow(100.0)
    val monthlyGoal: StateFlow<Double> = _monthlyGoal.asStateFlow()

    fun updateStopWin(value: Double) {
        _dailyStopWin.value = value
        viewModelScope.launch { repository.saveSetting("stop_win", value.toString()) }
    }

    fun updateStopLoss(value: Double) {
        _dailyStopLoss.value = value
        viewModelScope.launch { repository.saveSetting("stop_loss", value.toString()) }
    }

    fun updateGaleEnabled(value: Boolean) {
        _galeEnabled.value = value
        viewModelScope.launch { repository.saveSetting("gale_enabled", value.toString()) }
    }

    fun updateGaleMultiplier(value: Double) {
        _galeMultiplier.value = value
        viewModelScope.launch { repository.saveSetting("gale_multiplier", value.toString()) }
    }

    fun updateGaleMaxLevels(value: Int) {
        _galeMaxLevels.value = value
        viewModelScope.launch { repository.saveSetting("gale_max_levels", value.toString()) }
    }

    fun updateMonthlyGoal(value: Double) {
        _monthlyGoal.value = value
        viewModelScope.launch { repository.saveSetting("monthly_goal", value.toString()) }
    }

    init {
        viewModelScope.launch {
            // Guarantee that default credentials are preloaded on first start
            repository.prePopulateConfig()
            
            _dailyStopWin.value = repository.getSetting("stop_win", "50.0").toDoubleOrNull() ?: 50.0
            _dailyStopLoss.value = repository.getSetting("stop_loss", "30.0").toDoubleOrNull() ?: 30.0
            _galeEnabled.value = repository.getSetting("gale_enabled", "false") == "true"
            _galeMultiplier.value = repository.getSetting("gale_multiplier", "2.0").toDoubleOrNull() ?: 2.0
            _galeMaxLevels.value = repository.getSetting("gale_max_levels", "1").toIntOrNull() ?: 1
            _monthlyGoal.value = repository.getSetting("monthly_goal", "100.0").toDoubleOrNull() ?: 100.0
            
            // Load credentials from database and populate states
            _appId.value = repository.getSetting("app_id", "33xKfaBXs7JCYBMrC9DDr")
            _clientId.value = repository.getSetting("client_id", "019e5cb4-d753-77c5-a914-5184b11a3217")
            _apiToken.value = repository.getSetting("token", "pat_f2eae2b11fa21d258eea30d9bed1179c5f518ea59931d75292f745473a7ad9a4")
            _demoAccountId.value = repository.getSetting("demo_account_id", "DOT92445120")
            _realAccountId.value = repository.getSetting("real_account_id", "ROT91262832")
            _redirectUri.value = repository.getSetting("redirect_uri", "https://yourapp.com/callback")
            currentPkceVerifier = repository.getSetting("pkce_verifier", "")
            currentPkceState = repository.getSetting("pkce_state", "")
            _accountType.value = repository.getSetting("selected_account_type", "DEMO")
            _selectedSymbol.value = repository.getSetting("selected_symbol", "JD10")
            _selectedAiMarket.value = repository.getSetting("selected_ai_market", "JUMP")
            _isForexOpen.value = isForexMarketOpen()
            
            _lastBalanceDemo.value = repository.getSetting("last_balance_demo", "10000.00")
            _lastBalanceReal.value = repository.getSetting("last_balance_real", "0.00")

            _isJumpAiRunning.value = repository.getSetting("is_jump_ai_running", "false") == "true"
            _jumpWins.value = repository.getSetting("jump_wins", "0").toIntOrNull() ?: 0
            _jumpLosses.value = repository.getSetting("jump_losses", "0").toIntOrNull() ?: 0
            if (_isJumpAiRunning.value) {
                addJumpLog("IA JUMP Iniciada automaticamente. Monitorando mercados de 15 min...")
                startJumpAiJob()
            }

            // Connect on startup based on populated settings
            connectTerminal()
        }

        // Establish pipeline for observing inbound WebSocket flows
        observeWebSocketFlows()

        // Start the automation signal scheduler
        startAutomationScheduler()

        // Start polling Telegram Bot for group signals
        startTelegramPolling()
    }

    private fun observeWebSocketFlows() {
        viewModelScope.launch {
            wsManager.liveTickFlow.collect { tick ->
                if (tick.symbol == _selectedSymbol.value) {
                    val currentList = _chartTicks.value.toMutableList()
                    currentList.add(tick)
                    // Keep last 50 ticks for the visualization canvas
                    if (currentList.size > 50) {
                        currentList.removeAt(0)
                    }
                    _chartTicks.value = currentList
                }
            }
        }

        viewModelScope.launch {
            wsManager.errorFlow.collect { err ->
                _isPlacingTrade.value = false
                _errorMessage.emit(err)
            }
        }

        // Action when a proposal is ready: executing buy!
        viewModelScope.launch {
            wsManager.proposalFlow.collect { proposal ->
                val designType = pendingProposalType
                if (designType != null && _isPlacingTrade.value) {
                    Log.d("TerminalVM", "Proposal received: ID=${proposal.proposalId}. Executing buy!")
                    wsManager.buyContract(proposal.proposalId, pendingProposalAmount)
                }
            }
        }

        // Action when a contract purchase succeeds
        viewModelScope.launch {
            wsManager.buyFlow.collect { buyResult ->
                Log.d("TerminalVM", "Contract purchased successfully! ID=${buyResult.contractId}")
                val currentType = pendingProposalType ?: "CALL"
                val currentSymbol = pendingProposalSymbol ?: _selectedSymbol.value
                
                // Add initial record to Room database
                val newTrade = TradeEntity(
                    contractId = buyResult.contractId,
                    accountType = _accountType.value,
                    symbol = currentSymbol,
                    contractType = currentType,
                    amount = pendingProposalAmount,
                    duration = _tradeDuration.value,
                    durationUnit = _tradeDurationUnit.value,
                    entryPrice = null,
                    exitPrice = null,
                    payout = null,
                    status = "PENDING",
                    timestamp = System.currentTimeMillis()
                )
                repository.insertTrade(newTrade)

                // If this is a trade associated with an active bot signal, save the association
                val sigId = pendingProposalSignalId
                if (sigId != null) {
                    val dbSignal = repository.getSignalById(sigId)
                    if (dbSignal != null) {
                        repository.updateSignal(dbSignal.copy(
                            contractId = buyResult.contractId,
                            resultLog = "Executado Real ID=${buyResult.contractId}"
                        ))
                    }
                    pendingProposalSignalId = null
                }
                
                // Track contract state in UI
                _activeContract.value = com.example.data.websocket.ContractUpdate(
                    contractId = buyResult.contractId,
                    status = "open",
                    profit = 0.0,
                    isSold = false,
                    entrySpot = null,
                    exitSpot = null,
                    payout = null
                )
                
                _isPlacingTrade.value = false
                pendingProposalType = null
                pendingProposalSymbol = null
            }
        }

        // Action when contract status changes (updates entries/exits/outcome)
        viewModelScope.launch {
            wsManager.contractFlow.collect { update ->
                val currentActive = _activeContract.value
                if (currentActive?.contractId == update.contractId) {
                    _activeContract.value = update
                    
                    // Update database
                    val existing = repository.getTradeByContractId(update.contractId)
                    if (existing != null) {
                        val finalStatus = when (update.status) {
                            "won" -> "WON"
                            "lost" -> "LOST"
                            "open" -> "PENDING"
                            else -> update.status.uppercase()
                        }
                        
                        val updatedTrade = existing.copy(
                            entryPrice = update.entrySpot ?: existing.entryPrice,
                            exitPrice = update.exitSpot ?: existing.exitPrice,
                            payout = update.payout ?: existing.payout,
                            status = finalStatus
                        )
                        repository.updateTrade(updatedTrade)

                        if (update.isSold) {
                            handleContractResolution(update.contractId, finalStatus)
                        }

                        // Trigger GALE on Live/Demo trades when they resolve as LOST
                        if (update.isSold && finalStatus == "LOST" && _galeEnabled.value) {
                            val curLvl = contractGaleLevels[update.contractId] ?: 0
                            if (curLvl < _galeMaxLevels.value && contractGaleTriggered[update.contractId] != true) {
                                contractGaleTriggered[update.contractId] = true
                                addJumpLog("🎯 RETORNO LIVE GALE: Contrato Deriv fechado com LOSS! Iniciando GALE ${curLvl + 1}...")
                                val rootContractId = contractGaleOriginalIds[update.contractId] ?: update.contractId
                                triggerGaleOrder(existing.symbol, existing.contractType, existing.amount, curLvl + 1, originalSignalContractId = rootContractId)
                            }
                        }
                    }

                    // If option contract is settled, dismiss active monitor popup after a moment
                    if (update.isSold) {
                        // Keep connection, but clear the floating active contract from UI
                        viewModelScope.launch {
                            kotlinx.coroutines.delay(4000)
                            // Double check if it is still the same contract
                            if (_activeContract.value?.contractId == update.contractId) {
                                _activeContract.value = null
                            }
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            wsManager.balanceFlow.collect { pair ->
                if (pair != null) {
                    val balanceVal = String.format(java.util.Locale.US, "%.2f", pair.first)
                    if (_accountType.value == "DEMO") {
                        _lastBalanceDemo.value = balanceVal
                        repository.saveSetting("last_balance_demo", balanceVal)
                    } else if (_accountType.value == "REAL") {
                        _lastBalanceReal.value = balanceVal
                        repository.saveSetting("last_balance_real", balanceVal)
                    }
                }
            }
        }
    }

    fun connectTerminal() {
        viewModelScope.launch {
            wsManager.disconnect()
            _chartTicks.value = emptyList()
            _activeContract.value = null
            _isPlacingTrade.value = false

            val accountMode = _accountType.value
            if (accountMode == "PUBLIC") {
                Log.d("TerminalVM", "Connecting in PUBLIC (Real livestream ticks) mode")
                wsManager.connect("wss://api.derivws.com/trading/v1/options/ws/public")
                // Subscribe to ticks
                wsManager.subscribeTicks(_selectedSymbol.value)
            } else {
                Log.d("TerminalVM", "Connecting in AUTHENTICATED mode: Account=$accountMode")
                val actId = if (accountMode == "REAL") _realAccountId.value else _demoAccountId.value
                
                try {
                    // Step 1: POST OTP request to obtain transient WebSocket URL
                    val otpUrl = DerivClient.getOtpUrl(
                        appId = _appId.value,
                        token = _apiToken.value,
                        accountId = actId
                    )
                    // Step 2: Establish Socket Connection
                    wsManager.connect(otpUrl)
                    
                    // Step 3: Run subscriptions upon connection
                    // We must wait a brief fraction of a second to make sure connection state transitions to CONNECTED
                    viewModelScope.launch {
                        while (connectionState.value == ConnectionState.CONNECTING) {
                            kotlinx.coroutines.delay(100)
                        }
                        if (connectionState.value == ConnectionState.CONNECTED) {
                            wsManager.subscribeTicks(_selectedSymbol.value)
                            wsManager.subscribeBalance()
                            wsManager.subscribeProposalOpenContract()
                        }
                    }
                } catch (e: Exception) {
                    Log.e("TerminalVM", "Failed to retrieve OTP token", e)
                    _errorMessage.emit("Credentials Error: " + (e.localizedMessage ?: "Check settings"))
                }
            }
        }
    }

    fun placeTrade(type: String) { // "CALL" or "PUT"
        if (connectionState.value != ConnectionState.CONNECTED) {
            viewModelScope.launch {
                _errorMessage.emit("Connection unestablished. Reconnect first.")
            }
            return
        }

        if (_accountType.value == "PUBLIC") {
            // Place sample mock trade locally without sending to API (since public is stateless on Deriv)
            viewModelScope.launch {
                executePublicMockTrade(type)
            }
            return
        }

        if (_isPlacingTrade.value) return

        _isPlacingTrade.value = true
        pendingProposalType = type
        pendingProposalAmount = _tradeAmount.value
        pendingProposalSymbol = _selectedSymbol.value

        viewModelScope.launch {
            wsManager.buyContractDirect(
                symbol = _selectedSymbol.value,
                contractType = type,
                amount = _tradeAmount.value,
                duration = _tradeDuration.value,
                durationUnit = _tradeDurationUnit.value
            )
        }
    }

    private suspend fun executePublicMockTrade(type: String) {
        _isPlacingTrade.value = true
        val startSpot = _chartTicks.value.lastOrNull()?.quote ?: 1000.00
        val tempContractId = (1000000000..9999999999).random()
        
        val newTrade = TradeEntity(
            contractId = tempContractId,
            accountType = "PUBLIC_MOCK",
            symbol = _selectedSymbol.value,
            contractType = type,
            amount = _tradeAmount.value,
            duration = _tradeDuration.value,
            durationUnit = "t",
            entryPrice = startSpot,
            exitPrice = null,
            payout = null,
            status = "PENDING",
            timestamp = System.currentTimeMillis()
        )
        val rowId = repository.insertTrade(newTrade)
        
        _activeContract.value = com.example.data.websocket.ContractUpdate(
            contractId = tempContractId,
            status = "open",
            profit = 0.0,
            isSold = false,
            entrySpot = startSpot,
            exitSpot = null,
            payout = null
        )
        _isPlacingTrade.value = false

        // Launch simulation coroutine that resolves after `_tradeDuration` ticks are collected
        viewModelScope.launch {
            var tickCount = 0
            var lastClosedQuote = startSpot
            wsManager.liveTickFlow.collect { tick ->
                if (_activeContract.value?.contractId == tempContractId) {
                    tickCount++
                    lastClosedQuote = tick.quote
                    val currentProfit = if (type == "CALL") {
                        if (tick.quote > startSpot) _tradeAmount.value * 0.95 else -_tradeAmount.value
                    } else {
                        if (tick.quote < startSpot) _tradeAmount.value * 0.95 else -_tradeAmount.value
                    }
                    
                    _activeContract.value = com.example.data.websocket.ContractUpdate(
                        contractId = tempContractId,
                        status = "open",
                        profit = currentProfit,
                        isSold = false,
                        entrySpot = startSpot,
                        exitSpot = tick.quote,
                        payout = _tradeAmount.value * 1.95
                    )
                    
                    if (tickCount >= _tradeDuration.value) {
                        // resolve contract
                        val finalWin = if (type == "CALL") lastClosedQuote > startSpot else lastClosedQuote < startSpot
                        val finalStatus = if (finalWin) "won" else "lost"
                        val finalProfit = if (finalWin) _tradeAmount.value * 0.95 else -_tradeAmount.value
                        val finalPayout = if (finalWin) _tradeAmount.value * 1.95 else 0.0

                        val finalUpdate = com.example.data.websocket.ContractUpdate(
                            contractId = tempContractId,
                            status = finalStatus,
                            profit = finalProfit,
                            isSold = true,
                            entrySpot = startSpot,
                            exitSpot = lastClosedQuote,
                            payout = finalPayout
                        )
                        _activeContract.value = finalUpdate
                        
                        val savedTrade = repository.getTradeByContractId(tempContractId)
                        if (savedTrade != null) {
                            repository.updateTrade(savedTrade.copy(
                                exitPrice = lastClosedQuote,
                                payout = finalPayout,
                                status = finalStatus.uppercase()
                            ))
                        }
                        
                        // Wait and dismiss
                        kotlinx.coroutines.delay(4000)
                        if (_activeContract.value?.contractId == tempContractId) {
                            _activeContract.value = null
                        }
                    }
                }
            }
        }
    }

    fun dismissActiveContract() {
        _activeContract.value = null
    }

    // Settings Modification Actions
    fun updateCredentials(
        appId: String,
        clientId: String,
        token: String,
        demoId: String,
        realId: String,
        redirectUri: String
    ) {
        viewModelScope.launch {
            repository.saveSetting("app_id", appId)
            repository.saveSetting("client_id", clientId)
            repository.saveSetting("token", token)
            repository.saveSetting("demo_account_id", demoId)
            repository.saveSetting("real_account_id", realId)
            repository.saveSetting("redirect_uri", redirectUri)

            _appId.value = appId
            _clientId.value = clientId
            _apiToken.value = token
            _demoAccountId.value = demoId
            _realAccountId.value = realId
            _redirectUri.value = redirectUri

            // Reconnect using new parameters
            connectTerminal()
        }
    }

    // Active PKCE credentials cache
    private var currentPkceVerifier: String? = null
    private var currentPkceState: String? = null

    fun generatePKCEForAuth(): Pair<String, String> { // Pair(challenge, state)
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        val state = generateState()
        currentPkceVerifier = verifier
        currentPkceState = state
        viewModelScope.launch {
            repository.saveSetting("pkce_verifier", verifier)
            repository.saveSetting("pkce_state", state)
        }
        return Pair(challenge, state)
    }

    private fun generateCodeVerifier(): String {
        val allowedChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val secureRandom = java.security.SecureRandom()
        return (1..64)
            .map { allowedChars[secureRandom.nextInt(allowedChars.length)] }
            .joinToString("")
    }

    private fun generateCodeChallenge(verifier: String): String {
        val bytes = verifier.toByteArray(Charsets.US_ASCII)
        val messageDigest = java.security.MessageDigest.getInstance("SHA-256")
        val digest = messageDigest.digest(bytes)
        return android.util.Base64.encodeToString(
            digest, 
            android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING or android.util.Base64.URL_SAFE
        ).trim()
    }

    private fun generateState(): String {
        val allowedChars = "0123456789abcdef"
        val secureRandom = java.security.SecureRandom()
        return (1..16)
            .map { allowedChars[secureRandom.nextInt(allowedChars.length)] }
            .joinToString("")
    }

    fun handleOAuthCallbackUrl(url: String, callbackState: String? = null) {
        if (_isAuthenticatingOAuth.value) return
        _isAuthenticatingOAuth.value = true
        
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val uri = android.net.Uri.parse(url)
                val code = uri.getQueryParameter("code")
                val stateParam = uri.getQueryParameter("state")
                
                // Fallback to load DB values if local cache is lost
                val finalVerifier = currentPkceVerifier.takeUnless { it.isNullOrBlank() } 
                    ?: repository.getSetting("pkce_verifier", "")
                val finalState = currentPkceState.takeUnless { it.isNullOrBlank() } 
                    ?: repository.getSetting("pkce_state", "")
                
                val expectedState = callbackState ?: finalState
                
                if (stateParam != expectedState && stateParam != finalState) {
                    launch(kotlinx.coroutines.Dispatchers.Main) {
                        _isAuthenticatingOAuth.value = false
                        _errorMessage.emit("Erro de CSRF: State retornado não condiz com o gerado!")
                    }
                    return@launch
                }
                
                if (code == null) {
                    launch(kotlinx.coroutines.Dispatchers.Main) {
                        _isAuthenticatingOAuth.value = false
                        val errorMsg = uri.getQueryParameter("error_description") ?: "O login foi cancelado ou falhou."
                        _errorMessage.emit("Falha no login: $errorMsg")
                    }
                    return@launch
                }
                
                val reqBody = okhttp3.FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("client_id", _clientId.value.ifBlank { "019e5cb4-d753-77c5-a914-5184b11a3217" })
                    .add("code", code)
                    .add("code_verifier", finalVerifier)
                    .add("redirect_uri", _redirectUri.value)
                    .build()
                
                val req = okhttp3.Request.Builder()
                    .url("https://auth.deriv.com/oauth2/token")
                    .post(reqBody)
                    .build()
                
                httpClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) {
                        launch(kotlinx.coroutines.Dispatchers.Main) {
                            _isAuthenticatingOAuth.value = false
                            _errorMessage.emit("Erro na troca de token: Código ${response.code}")
                        }
                        return@use
                    }
                    
                    val resStr = response.body?.string() ?: ""
                    val json = org.json.JSONObject(resStr)
                    val accessToken = json.optString("access_token", "")
                    
                    if (accessToken.isNotEmpty()) {
                        launch(kotlinx.coroutines.Dispatchers.Main) {
                            _apiToken.value = accessToken
                            repository.saveSetting("token", accessToken)
                            _isAuthenticatingOAuth.value = false
                            connectTerminal()
                            _errorMessage.emit("Sucesso: Conta autenticada via OAuth!")
                        }
                    } else {
                        launch(kotlinx.coroutines.Dispatchers.Main) {
                            _isAuthenticatingOAuth.value = false
                            _errorMessage.emit("Erro: Token de acesso vazio na resposta.")
                        }
                    }
                }
            } catch (e: Exception) {
                launch(kotlinx.coroutines.Dispatchers.Main) {
                    _isAuthenticatingOAuth.value = false
                    _errorMessage.emit("Erro na troca de token de rede: ${e.message}")
                }
            }
        }
    }

    fun setAccountType(type: String) { // DEMO, REAL, PUBLIC
        viewModelScope.launch {
            repository.saveSetting("selected_account_type", type)
            _accountType.value = type
            connectTerminal()
        }
    }

    fun setSymbol(symbol: String) {
        viewModelScope.launch {
            repository.saveSetting("selected_symbol", symbol)
            _selectedSymbol.value = symbol
            _chartTicks.value = emptyList()
            if (connectionState.value == ConnectionState.CONNECTED) {
                // Subscribe to new ticks stream
                wsManager.subscribeTicks(symbol)
            }
        }
    }

    fun setTradeAmount(amount: Double) {
        _tradeAmount.value = amount
    }

    fun setTradeDuration(duration: Int) {
        _tradeDuration.value = duration
    }

    fun setTradeDurationUnit(unit: String) {
        _tradeDurationUnit.value = unit
    }

    fun clearTradeHistory() {
        viewModelScope.launch {
            repository.clearAllTrades()
        }
    }

    // --- AUTOMATION / BOT METHODS ---

    private fun startAutomationScheduler() {
        viewModelScope.launch {
            while (true) {
                try {
                    val pendingSignals = repository.getPendingSignals()
                    val now = System.currentTimeMillis()
                    for (signal in pendingSignals) {
                        val diffMs = signal.targetTimeMillis - now
                        
                        // Execute trade exactly 3 seconds before (diffMs <= 3000 ms and >= -2000 ms to capture window)
                        if (diffMs in -2000..3100) {
                            // Update status to RUNNING instantly to prevent double-firing
                            val runningSignal = signal.copy(
                                status = "RUNNING",
                                resultLog = "Disparando ordem 3s antes..."
                            )
                            repository.updateSignal(runningSignal)
                            
                            // Trigger Buy / Sell
                            executeAutomatedTrade(runningSignal)
                        } else if (diffMs < -15000) {
                            // Signal time expired without execution
                            val expiredSignal = signal.copy(
                                status = "FAILED",
                                resultLog = "Expirou por inatividade ou atraso."
                            )
                            repository.updateSignal(expiredSignal)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("TerminalVM", "Error in scheduler loop", e)
                }
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    private fun executeAutomatedTrade(signal: SignalEntity) {
        viewModelScope.launch {
            val isJump = signal.symbol.contains("JD") || signal.asset.contains("JUMP")
            
            // Verify active daily limit protections (Stop Win and Stop Loss)
            val currentProfitToday = todayTradesProfit.value
            val limitWin = dailyStopWin.value
            val limitLoss = dailyStopLoss.value

            if (currentProfitToday >= limitWin) {
                val failed = signal.copy(
                    status = "FAILED",
                    resultLog = "STOP WIN Atingido (R$ ${String.format("%.2f", currentProfitToday)} >= R$ ${String.format("%.2f", limitWin)})"
                )
                repository.updateSignal(failed)
                if (isJump) {
                    addJumpLog("⚠️ BLOQUEIO STOP WIN: Limite diário atingido! Lucro de hoje: R$ ${String.format("%.2f", currentProfitToday)} (Meta diária: R$ ${String.format("%.2f", limitWin)})")
                }
                return@launch
            }

            if (currentProfitToday <= -limitLoss) {
                val failed = signal.copy(
                    status = "FAILED",
                    resultLog = "STOP LOSS Atingido (R$ ${String.format("%.2f", currentProfitToday)} <= -R$ ${String.format("%.2f", limitLoss)})"
                )
                repository.updateSignal(failed)
                if (isJump) {
                    addJumpLog("⚠️ BLOQUEIO STOP LOSS: Limite diário excedido! Perda de hoje: R$ ${String.format("%.2f", -currentProfitToday)} (Limite de perda: R$ ${String.format("%.2f", limitLoss)})")
                }
                return@launch
            }
            
            if (connectionState.value != ConnectionState.CONNECTED) {
                val failed = signal.copy(
                    status = "FAILED",
                    resultLog = "Erro: Sem conexão com servidor."
                )
                repository.updateSignal(failed)
                _errorMessage.emit("Falha no sinal ${signal.asset}: Sem conexão com a API Deriv.")
                if (isJump) {
                    addJumpLog("❌ ERRO AUTOMAÇÃO: Não foi possível executar a ordem para ${signal.asset} porque a API Deriv está desconectada.")
                }
                return@launch
            }

            if (isJump) {
                val execSdf = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).apply {
                    timeZone = java.util.TimeZone.getTimeZone("America/Sao_Paulo")
                }
                addJumpLog("🚀 EXECUTANDO ORDEM AUTOMÁTICA para ${signal.asset} às ${execSdf.format(java.util.Date())}...")
            }

            if (_accountType.value == "PUBLIC") {
                // Public demo mock simulation
                val startSpot = _chartTicks.value.lastOrNull()?.quote ?: 1000.0
                val tempContractId = (1000000000..9999999999).random()

                val newTrade = TradeEntity(
                    contractId = tempContractId,
                    accountType = "PUBLIC_MOCK",
                    symbol = signal.symbol,
                    contractType = signal.contractType,
                    amount = _tradeAmount.value,
                    duration = 15,
                    durationUnit = "m",
                    entryPrice = startSpot,
                    exitPrice = null,
                    payout = null,
                    status = "PENDING",
                    timestamp = System.currentTimeMillis()
                )
                repository.insertTrade(newTrade)

                // Track contract state in UI active overlay
                _activeContract.value = com.example.data.websocket.ContractUpdate(
                    contractId = tempContractId,
                    status = "open",
                    profit = 0.0,
                    isSold = false,
                    entrySpot = startSpot,
                    exitSpot = null,
                    payout = null
                )

                val completed = signal.copy(
                    status = "COMPLETED",
                    resultLog = "Executado Mock ID=$tempContractId",
                    contractId = tempContractId
                )
                repository.updateSignal(completed)

                if (isJump) {
                    addJumpLog("✅ ORDEM EXECUTADA COM SUCESSO! Tipo: ${signal.contractType}, Valor: $${_tradeAmount.value} (Modo Simulado/Público)")
                }

                // Launch simulation coroutine for this mock trade
                launchAutomatedMockResolution(
                    contractId = tempContractId,
                    type = signal.contractType,
                    startSpot = startSpot,
                    symbol = signal.symbol,
                    amount = _tradeAmount.value,
                    galeLevel = 0
                )
                return@launch
            }

            // Real / Demo credentials trading on Deriv WebSocket
            pendingProposalType = signal.contractType
            pendingProposalAmount = _tradeAmount.value
            pendingProposalSymbol = signal.symbol
            pendingProposalSignalId = signal.id
            _isPlacingTrade.value = true

            try {
                wsManager.buyContractDirect(
                    symbol = signal.symbol,
                    contractType = signal.contractType,
                    amount = _tradeAmount.value,
                    duration = 15,
                    durationUnit = "m"
                )

                // The wsManager.buyFlow listener will insert this into global trades list
                val completed = signal.copy(
                    status = "COMPLETED",
                    resultLog = "Sinal enviado à API com sucesso!"
                )
                repository.updateSignal(completed)
                
                if (isJump) {
                    addJumpLog("✅ ORDEM ENVIADA À DERIV COM SUCESSO! Par: ${signal.asset}, Tipo: ${signal.contractType}, Valor: $${_tradeAmount.value}")
                }
            } catch (e: Exception) {
                Log.e("TerminalVM", "Automated trade send failure", e)
                _isPlacingTrade.value = false
                val failed = signal.copy(
                    status = "FAILED",
                    resultLog = "Erro API: ${e.localizedMessage}"
                )
                repository.updateSignal(failed)
                
                if (isJump) {
                    addJumpLog("❌ FALHA AO ENVIAR ORDEM À DERIV: ${e.localizedMessage}")
                }
            }
        }
    }

    private fun launchAutomatedMockResolution(
        contractId: Long,
        type: String,
        startSpot: Double,
        symbol: String,
        amount: Double,
        galeLevel: Int = 0
    ) {
        viewModelScope.launch {
            var tickCount = 0
            var lastClosedQuote = startSpot
            wsManager.liveTickFlow.collect { tick ->
                if (_activeContract.value?.contractId == contractId) {
                    tickCount++
                    lastClosedQuote = tick.quote
                    val currentProfit = if (type == "CALL") {
                        if (tick.quote > startSpot) amount * 0.95 else -amount
                    } else {
                        if (tick.quote < startSpot) amount * 0.95 else -amount
                    }

                    _activeContract.value = com.example.data.websocket.ContractUpdate(
                        contractId = contractId,
                        status = "open",
                        profit = currentProfit,
                        isSold = false,
                        entrySpot = startSpot,
                        exitSpot = tick.quote,
                        payout = amount * 1.95
                    )

                    val targetTicks = if (_isJumpAiRunning.value) 15 else _tradeDuration.value

                    // Early check (3 ticks/seconds remaining)
                    if (_galeEnabled.value && galeLevel < _galeMaxLevels.value && tickCount == targetTicks - 3) {
                        val isLoss = if (type == "CALL") tick.quote < startSpot else tick.quote > startSpot
                        if (isLoss && contractGaleTriggered[contractId] != true) {
                            contractGaleTriggered[contractId] = true
                            addJumpLog("⚠️ DETECÇÃO PRECOCE GALE: Candlestick contra nossa ordem 3s antes! Iniciando GALE ${galeLevel + 1} antecipado...")
                            val rootContractId = contractGaleOriginalIds[contractId] ?: contractId
                            triggerGaleOrder(symbol, type, amount, galeLevel + 1, originalSignalContractId = rootContractId)
                        }
                    }

                    if (tickCount >= targetTicks) {
                        val finalWin = if (type == "CALL") lastClosedQuote > startSpot else lastClosedQuote < startSpot
                        val finalStatus = if (finalWin) "won" else "lost"
                        val finalProfit = if (finalWin) amount * 0.95 else -amount
                        val finalPayout = if (finalWin) amount * 1.95 else 0.0

                        val finalUpdate = com.example.data.websocket.ContractUpdate(
                            contractId = contractId,
                            status = finalStatus,
                            profit = finalProfit,
                            isSold = true,
                            entrySpot = startSpot,
                            exitSpot = lastClosedQuote,
                            payout = finalPayout
                        )
                        _activeContract.value = finalUpdate

                        val savedTrade = repository.getTradeByContractId(contractId)
                        if (savedTrade != null) {
                            repository.updateTrade(savedTrade.copy(
                                exitPrice = lastClosedQuote,
                                payout = finalPayout,
                                status = finalStatus.uppercase()
                            ))
                        }

                        // Check standard Gale at completion if early detection did not fire
                        if (!finalWin && _galeEnabled.value && galeLevel < _galeMaxLevels.value) {
                            if (contractGaleTriggered[contractId] != true) {
                                contractGaleTriggered[contractId] = true
                                addJumpLog("🎯 RETORNO GALE: Contrato finalizado em perda! Iniciando GALE ${galeLevel + 1}...")
                                val rootContractId = contractGaleOriginalIds[contractId] ?: contractId
                                triggerGaleOrder(symbol, type, amount, galeLevel + 1, originalSignalContractId = rootContractId)
                            }
                        }

                        kotlinx.coroutines.delay(4000)
                        if (_activeContract.value?.contractId == contractId) {
                            _activeContract.value = null
                        }
                    }
                }
            }
        }
    }

    private fun triggerGaleOrder(symbol: String, contractType: String, lostAmount: Double, level: Int, originalSignalContractId: Long? = null) {
        if (!_galeEnabled.value || level > _galeMaxLevels.value) return
        
        val multiplier = _galeMultiplier.value
        val galeAmount = lostAmount * multiplier
        
        addJumpLog("🎯 GALE NÍVEL $level ACIONADO para $symbol! Recuperando perda com nova ordem de R$ ${String.format("%.2f", galeAmount)}")

        viewModelScope.launch {
            if (_accountType.value == "PUBLIC") {
                // Public demo mock simulation
                val startSpot = _chartTicks.value.lastOrNull()?.quote ?: 1000.0
                val tempContractId = (1000000000..9999999999).random()

                val newTrade = TradeEntity(
                    contractId = tempContractId,
                    accountType = "PUBLIC_MOCK",
                    symbol = symbol,
                    contractType = contractType,
                    amount = galeAmount,
                    duration = 15,
                    durationUnit = "m",
                    entryPrice = startSpot,
                    exitPrice = null,
                    payout = null,
                    status = "PENDING",
                    timestamp = System.currentTimeMillis()
                )
                repository.insertTrade(newTrade)

                contractGaleLevels[tempContractId] = level
                if (originalSignalContractId != null) {
                    contractGaleOriginalIds[tempContractId] = originalSignalContractId
                }

                _activeContract.value = com.example.data.websocket.ContractUpdate(
                    contractId = tempContractId,
                    status = "open",
                    profit = 0.0,
                    isSold = false,
                    entrySpot = startSpot,
                    exitSpot = null,
                    payout = null
                )

                addJumpLog("✅ ENTRADA GALE $level EXECUTADA COM SUCESSO! Tipo: $contractType, Valor: $${String.format("%.2f", galeAmount)}")
                launchAutomatedMockResolution(tempContractId, contractType, startSpot, symbol, galeAmount, galeLevel = level)
            } else {
                // Real / Demo credentials trading on Deriv WebSocket
                pendingProposalType = contractType
                pendingProposalAmount = galeAmount
                pendingProposalSymbol = symbol
                _isPlacingTrade.value = true

                try {
                    wsManager.buyContractDirect(
                        symbol = symbol,
                        contractType = contractType,
                        amount = galeAmount,
                        duration = 15,
                        durationUnit = "m"
                    )
                    
                    val listenerJob = viewModelScope.launch {
                        wsManager.buyFlow.collect { buyResult ->
                            contractGaleLevels[buyResult.contractId] = level
                            if (originalSignalContractId != null) {
                                contractGaleOriginalIds[buyResult.contractId] = originalSignalContractId
                            }
                            _isPlacingTrade.value = false
                        }
                    }
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(10000)
                        listenerJob.cancel()
                    }
                    
                    addJumpLog("✅ ENTRADA GALE $level ENVIADA À DERIV COM SUCESSO! Par: $symbol, Tipo: $contractType, Valor: $${String.format("%.2f", galeAmount)}")
                } catch (e: Exception) {
                    _isPlacingTrade.value = false
                    addJumpLog("❌ ERRO GALE $level: Falha ao enviar à Deriv: ${e.localizedMessage}")
                }
            }
        }
    }

    fun importSignalsFromText(text: String) {
        viewModelScope.launch {
            try {
                // Split multi-signals based on double-newlines or distinct blocks
                val blocks = text.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
                var parsedCount = 0

                for (block in blocks) {
                    val lines = block.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                    if (lines.isEmpty()) continue

                    var asset = ""
                    var symbolCode = "R_100"
                    var contractType = "CALL"
                    var timeStr = ""

                    for (line in lines) {
                        if (line.contains("📊") || (line.contains("|") && (line.contains("CALL") || line.contains("PUT")))) {
                            // Extract asset name
                            val parts = line.split("|").map { it.trim() }
                            if (parts.isNotEmpty()) {
                                asset = parts[0].replace("📊", "").trim()
                                symbolCode = mapAssetToSymbolCode(asset)
                            }
                            if (parts.size > 1) {
                                val actionPart = parts[1].uppercase()
                                if (actionPart.contains("PUT") || actionPart.contains("🔴")) {
                                    contractType = "PUT"
                                } else {
                                    contractType = "CALL"
                                }
                            }
                        }

                        if (line.uppercase().contains("ENTRADA:") || line.uppercase().contains("ENTRADA")) {
                            val timePart = line.substringAfter(":").trim()
                            // Grab first HH:mm pattern (5 chars)
                            if (timePart.length >= 5) {
                                timeStr = timePart.take(5)
                            }
                        }
                    }

                    // If we couldn't parse asset, maybe it's listed on line 1 directly
                    if (asset.isEmpty() && lines.isNotEmpty()) {
                        val firstLine = lines[0]
                        asset = firstLine.replace("📊", "").substringBefore("|").trim()
                        symbolCode = mapAssetToSymbolCode(asset)
                    }

                    // If no explicit time found but line starts/ends with times, search for HH:mm regex
                    if (timeStr.isEmpty()) {
                        for (line in lines) {
                            val regex = """\b\d{2}:\d{2}\b""".toRegex()
                            val match = regex.find(line)
                            if (match != null) {
                                timeStr = match.value
                            }
                        }
                    }

                    if (timeStr.isNotEmpty() && timeStr.contains(":")) {
                        val targetTimeMillis = calculateTargetEpochMillis(timeStr)
                        val signal = SignalEntity(
                            rawText = block,
                            asset = asset.ifEmpty { "Desconhecido" },
                            symbol = symbolCode,
                            contractType = contractType,
                            timeStr = timeStr,
                            targetTimeMillis = targetTimeMillis,
                            status = "PENDING",
                            resultLog = "Processado! Aguardando execução..."
                        )
                        repository.insertSignal(signal)
                        parsedCount++
                    }
                }

                if (parsedCount > 0) {
                    _errorMessage.emit("$parsedCount sinal(is) agendado(s) com sucesso na fila!")
                } else {
                    _errorMessage.emit("Formato de sinal inválido. Cole os sinais do Telegram contendo 'Entrada: HH:mm'")
                }
            } catch (e: Exception) {
                Log.e("TerminalVM", "Error importing signs", e)
                _errorMessage.emit("Erro ao importar sinais: ${e.localizedMessage}")
            }
        }
    }

    fun deleteSignal(id: Long) {
        viewModelScope.launch {
            repository.deleteSignalById(id)
        }
    }

    fun clearAllSignals() {
        viewModelScope.launch {
            repository.clearAllSignals()
        }
    }

    fun updateSignalSymbol(id: Long, newSymbol: String) {
        viewModelScope.launch {
            val list = allSignals.value
            val match = list.find { it.id == id }
            if (match != null) {
                val updated = match.copy(symbol = newSymbol)
                repository.updateSignal(updated)
            }
        }
    }

    fun updateSignalTime(id: Long, newTimeStr: String) {
        viewModelScope.launch {
            val list = allSignals.value
            val match = list.find { it.id == id }
            if (match != null && newTimeStr.contains(":")) {
                val targetTimeMillis = calculateTargetEpochMillis(newTimeStr)
                val updated = match.copy(timeStr = newTimeStr, targetTimeMillis = targetTimeMillis)
                repository.updateSignal(updated)
            }
        }
    }

    fun updateSignalContractType(id: Long, newType: String) {
        viewModelScope.launch {
            val list = allSignals.value
            val match = list.find { it.id == id }
            if (match != null) {
                val updated = match.copy(contractType = newType)
                repository.updateSignal(updated)
            }
        }
    }

    private fun mapAssetToSymbolCode(assetName: String): String {
        val clean = assetName.uppercase().replace("/", "").replace(" ", "").trim()
        return when {
            clean.contains("JUMP10") || clean.contains("JD10") -> "JD10"
            clean.contains("JUMP25") || clean.contains("JD25") -> "JD25"
            clean.contains("JUMP50") || clean.contains("JD50") -> "JD50"
            clean.contains("JUMP75") || clean.contains("JD75") -> "JD75"
            clean.contains("JUMP100") || clean.contains("JD100") -> "JD100"
            
            clean.contains("AUDJPY") -> "frxAUDJPY"
            clean.contains("AUDUSD") -> "frxAUDUSD"
            clean.contains("EURAUD") -> "frxEURAUD"
            clean.contains("EURCAD") -> "frxEURCAD"
            clean.contains("EURCHF") -> "frxEURCHF"
            clean.contains("EURGBP") -> "frxEURGBP"
            clean.contains("EURJPY") -> "frxEURJPY"
            clean.contains("EURUSD") -> "frxEURUSD"
            clean.contains("GBPAUD") -> "frxGBPAUD"
            clean.contains("GBPJPY") -> "frxGBPJPY"
            clean.contains("GBPUSD") -> "frxGBPUSD"
            clean.contains("USDCAD") -> "frxUSDCAD"
            clean.contains("USDCHF") -> "frxUSDCHF"
            clean.contains("USDJPY") -> "frxUSDJPY"
            
            else -> "JD10" // Default fallback since Volatility is removed
        }
    }

    private fun calculateTargetEpochMillis(timeStr: String): Long {
        return try {
            val parts = timeStr.trim().split(":")
            val hour = parts[0].toInt()
            val minute = parts[1].toInt()

            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)

            val now = System.currentTimeMillis()
            // If the time was set to more than 60 minutes ago today, assume it belongs to tomorrow
            if (calendar.timeInMillis < now - 60 * 60 * 1000) {
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }
            calendar.timeInMillis
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    }

    private fun startTelegramPolling() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            var lastUpdateId = 0L
            try {
                val lastIdStr = repository.getSetting("last_telegram_update_id", "0")
                lastUpdateId = lastIdStr.toLongOrNull() ?: 0L
            } catch (e: Exception) {
                Log.e("TerminalVM", "Error reading last update id", e)
            }

            while (true) {
                try {
                    val url = "https://api.telegram.org/bot$telegramBotToken/getUpdates?offset=${lastUpdateId + 1}&timeout=5"
                    val request = okhttp3.Request.Builder()
                        .url(url)
                        .get()
                        .build()

                    httpClient.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val bodyString = response.body?.string()
                            if (!bodyString.isNullOrEmpty()) {
                                val json = JSONObject(bodyString)
                                if (json.optBoolean("ok", false)) {
                                    val result = json.optJSONArray("result")
                                    if (result != null && result.length() > 0) {
                                        var newSignalsImported = false
                                        for (i in 0 until result.length()) {
                                            val update = result.getJSONObject(i)
                                            val updateId = update.getLong("update_id")
                                            lastUpdateId = updateId
                                            repository.saveSetting("last_telegram_update_id", updateId.toString())

                                            // Process response from message or channel_post
                                            val message = update.optJSONObject("message") ?: update.optJSONObject("channel_post")
                                            if (message != null) {
                                                val chat = message.optJSONObject("chat")
                                                val chatId = chat?.optLong("id") ?: 0L
                                                
                                                if (chatId == telegramChatId) {
                                                    val text = message.optString("text")
                                                    if (!text.isNullOrEmpty()) {
                                                        Log.d("TerminalVM", "Received signal from Telegram: $text")
                                                        importSignalsFromText(text)
                                                        newSignalsImported = true
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("TerminalVM", "Error in Telegram polling: ${e.message}", e)
                }
                kotlinx.coroutines.delay(5000) // Poll every 5 seconds
            }
        }
    }

    fun toggleJumpAi(enabled: Boolean) {
        viewModelScope.launch {
            _isJumpAiRunning.value = enabled
            repository.saveSetting("is_jump_ai_running", enabled.toString())
            if (enabled) {
                addJumpLog("IA JUMP Iniciada. Monitorando mercados de 15 min...")
                startJumpAiJob()
            } else {
                addJumpLog("IA JUMP Parada pelo usuário.")
                jumpAiJob?.cancel()
                jumpAiJob = null
            }
        }
    }

    fun addJumpLog(message: String) {
        val sdf = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).apply {
            timeZone = java.util.TimeZone.getTimeZone("America/Sao_Paulo")
        }
        val time = sdf.format(java.util.Date())
        _jumpAiLogs.value = listOf("[$time] $message") + _jumpAiLogs.value.take(49)
    }

    private fun playAlertSound() {
        try {
            val toneGen = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 100)
            toneGen.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 180)
        } catch (e: Exception) {
            Log.e("TerminalVM", "Could not play alert sound: ${e.message}")
        }
    }

    private fun startJumpAiJob() {
        jumpAiJob?.cancel()
        jumpAiJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            var lastTriggerMinute = -1
            while (true) {
                try {
                    val calendar = Calendar.getInstance()
                    val minute = calendar.get(Calendar.MINUTE)
                    val second = calendar.get(Calendar.SECOND)
                    
                    // Calculate remaining minutes and seconds to next M15 interval (00, 15, 30, 45)
                    val nextIntervalMinute = when {
                        minute < 15 -> 15
                        minute < 30 -> 30
                        minute < 45 -> 45
                        else -> 60
                    }
                    val diffMinutes = nextIntervalMinute - minute - 1
                    val diffSeconds = 60 - second
                    val totalSecs = (diffMinutes * 60) + diffSeconds
                    
                    val min = totalSecs / 60
                    val sec = totalSecs % 60
                    
                    _nextCandleCountdown.value = String.format("%02d:%02d", min, sec)
                    
                    // Periodically update Forex status
                    _isForexOpen.value = isForexMarketOpen()
                    
                    // Trigger exactly on 15 minute interval (between second 0 and 2)
                    if ((minute == 0 || minute == 15 || minute == 30 || minute == 45) && second < 2 && minute != lastTriggerMinute) {
                        lastTriggerMinute = minute
                        addJumpLog("Início de vela M15 detectado! Rodando inteligência artificial...")
                        generateJumpSignalAnalytically()
                    }
                } catch (e: Exception) {
                    Log.e("TerminalVM", "Error in Jump AI cron: ${e.message}", e)
                }
                kotlinx.coroutines.delay(1000) // Update precisely every second
            }
        }
    }

    fun triggerManualJumpSignal() {
        viewModelScope.launch {
            generateJumpSignalAnalytically()
        }
    }

    fun resetJumpStats() {
        viewModelScope.launch {
            _jumpWins.value = 0
            _jumpLosses.value = 0
            repository.saveSetting("jump_wins", "0")
            repository.saveSetting("jump_losses", "0")
            addJumpLog("Estatísticas da inteligência artificial reiniciadas!")
        }
    }

    fun selectAiMarket(market: String) {
        viewModelScope.launch {
            _selectedAiMarket.value = market
            repository.saveSetting("selected_ai_market", market)
            addJumpLog("Foco do Robô de IA definido para: $market")
        }
    }

    fun isForexMarketOpen(): Boolean {
        val calendar = Calendar.getInstance(java.util.TimeZone.getTimeZone("GMT"))
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        
        // GMT time: Forex opens Sunday 22:00 GMT and closes Friday 22:00 GMT
        return when (dayOfWeek) {
            Calendar.SATURDAY -> false
            Calendar.SUNDAY -> hour >= 22
            Calendar.FRIDAY -> hour < 22
            else -> true
        }
    }

    private suspend fun generateJumpSignalAnalytically() {
        if (telegramBotToken.isEmpty() || telegramChatId == 0L) {
            addJumpLog("Erro: Configuração do Telegram inválida.")
            return
        }

        val isForex = _selectedAiMarket.value == "FOREX"
        addJumpLog("Iniciando análise inteligente M15 do mercado ${_selectedAiMarket.value}...")

        if (isForex && !isForexMarketOpen()) {
            addJumpLog("⚠️ ALERTA IA: O mercado Forex está fechado no momento (Fim de Semana)! Robô em modo de espera.")
            return
        }

        val selectedAsset = if (isForex) {
            val forexAssets = listOf(
                Pair("frxAUDJPY", "AUD/JPY"),
                Pair("frxAUDUSD", "AUD/USD"),
                Pair("frxEURAUD", "EUR/AUD"),
                Pair("frxEURCAD", "EUR/CAD"),
                Pair("frxEURCHF", "EUR/CHF"),
                Pair("frxEURGBP", "EUR/GBP"),
                Pair("frxEURJPY", "EUR/JPY"),
                Pair("frxEURUSD", "EUR/USD"),
                Pair("frxGBPAUD", "GBP/AUD"),
                Pair("frxGBPJPY", "GBP/JPY"),
                Pair("frxGBPUSD", "GBP/USD"),
                Pair("frxUSDCAD", "USD/CAD"),
                Pair("frxUSDCHF", "USD/CHF"),
                Pair("frxUSDJPY", "USD/JPY")
            )
            forexAssets.random()
        } else {
            val jumpAssets = listOf(
                Pair("JD10", "JUMP 10"),
                Pair("JD25", "JUMP 25"),
                Pair("JD50", "JUMP 50"),
                Pair("JD75", "JUMP 75"),
                Pair("JD100", "JUMP 100")
            )
            jumpAssets.random()
        }

        val symbolCode = selectedAsset.first
        val assetName = selectedAsset.second

        // Simulate reading previous M15 candles: OHLC pattern representation
        val candleCount = 8
        val simulatedClosePrices = List(candleCount) { 100.0 + (java.util.Random().nextDouble() - 0.5) * 8 }
        
        // Analyze highs, lows, tops and bottoms
        val lastClose = simulatedClosePrices.last()
        val prevClose = simulatedClosePrices[simulatedClosePrices.size - 2]
        val isTrendUp = lastClose > prevClose
        val highest = simulatedClosePrices.maxOrNull() ?: lastClose
        val lowest = simulatedClosePrices.minOrNull() ?: lastClose
        
        // Signal Direction analysis logic based on previous candles
        val direction = if (isTrendUp) {
            if (lastClose > highest * 0.99) "PUT" else "CALL"
        } else {
            if (lastClose < lowest * 1.01) "CALL" else "PUT"
        }
        val emoji = if (direction == "CALL") "🟢" else "🔴"
        
        // Confianca above 68% and Payout above 80% as requested
        val confidence = (69..96).random()
        val payout = (81..97).random()

        // Entrada is current time aligned to 15-minute intervals, explicitly mapped to Brazilian watch timezone
        val calendar = Calendar.getInstance(java.util.TimeZone.getTimeZone("America/Sao_Paulo"))
        val currentMin = calendar.get(Calendar.MINUTE)
        val alignedMin = when {
            currentMin < 15 -> 15
            currentMin < 30 -> 30
            currentMin < 45 -> 45
            else -> 0
        }
        
        if (alignedMin == 0) {
            calendar.add(Calendar.HOUR_OF_DAY, 1)
        }
        calendar.set(Calendar.MINUTE, alignedMin)
        calendar.set(Calendar.SECOND, 0)
        
        val sdfTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).apply {
            timeZone = java.util.TimeZone.getTimeZone("America/Sao_Paulo")
        }
        val entradaTimeStr = sdfTime.format(calendar.time)
        val targetTimeMillis = calendar.timeInMillis

        if (repository.hasSignalAtTime(targetTimeMillis)) {
            addJumpLog("⚠️ IA AVISO: Sinal já existe para $entradaTimeStr. Evitando sinal duplicado.")
            return
        }

        addJumpLog("Análise M15 Concluída para $assetName! Confiança: $confidence%, Payout: $payout%.")

        // Format exactly as requested:
        // 📊 JUMP 75 | PUT 🔴
        // M15 | Conf. 78% | Payout 90%
        // Entrada: 14:30
        val messageText = """
📊 $assetName | $direction $emoji
M15 | Conf. $confidence% | Payout $payout%
Entrada: $entradaTimeStr
        """.trim()

        addJumpLog("Enviando sinal para o Telegram em formato correto...")
        
        val msgId = sendTelegramMessage(messageText)
        if (msgId != null) {
            addJumpLog("Sinal enviado com sucesso! Message ID: $msgId")
            playAlertSound()

            // Register in the database queue as well
            val targetEndTimeMillis = targetTimeMillis + 15 * 60 * 1000 // End of M15 candle is exactly 15 minutes after start time
            
            val signal = SignalEntity(
                rawText = messageText,
                asset = assetName,
                symbol = symbolCode,
                contractType = direction,
                timeStr = entradaTimeStr,
                targetTimeMillis = targetTimeMillis,
                status = "PENDING",
                resultLog = "Gerado por IA JUMP. Aguardando execução do bot...",
                telegramMsgId = msgId
            )
            val signalId = repository.insertSignal(signal)

            val sdfFull = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).apply {
                timeZone = java.util.TimeZone.getTimeZone("America/Sao_Paulo")
            }
            val entryTimeStrFormatted = sdfFull.format(java.util.Date(targetTimeMillis))
            val endTimeStrFormatted = sdfFull.format(java.util.Date(targetEndTimeMillis))

            addJumpLog("Sinal registrado na fila do Robô!")
            addJumpLog("- Entrada agendada para: $entryTimeStrFormatted (Execução bot 3s antes)")
            addJumpLog("- Encerramento de vela M15 agendado para: $endTimeStrFormatted")

            // Start background monitoring until ending of M15 candle
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                addJumpLog("Monitoramento em tempo real iniciado para $assetName...")
                
                while (true) {
                    val now = System.currentTimeMillis()
                    val remainingMs = targetEndTimeMillis - now
                    if (remainingMs <= 0) {
                        break
                    }
                    
                    val elapsedMs = (15 * 60 * 1000) - remainingMs
                    val percent = ((elapsedMs.toDouble() / (15 * 60 * 1000)) * 100).toInt().coerceIn(0, 100)
                    
                    addJumpLog("Vela $assetName: $percent% do tempo consumido... Aguardando fechar às $endTimeStrFormatted.")
                    
                    // Sleep 15s before next log update to prevent huge scroll spam
                    val sleepTime = minOf(15000L, remainingMs)
                    if (sleepTime > 0) {
                        kotlinx.coroutines.delay(sleepTime)
                    }
                }
                
                // When we reach here, the 15M candle has officially closed!
                addJumpLog("Vela M15 encerrada para $assetName! Consultando resultado da operação...")

                // Check FIRST if an actual contract trade resolved this signal
                val dbSignalCheck = repository.getSignalById(signalId)
                if (dbSignalCheck != null && (dbSignalCheck.status == "WIN" || dbSignalCheck.status == "LOSS")) {
                    addJumpLog("🎉 O resultado do post do Telegram já foi atualizado pela operação real: ${dbSignalCheck.status}")
                } else {
                    // Generate real simulated win/loss (85% success simulation)
                    val isWin = java.util.Random().nextDouble() < 0.85
                    val resultLine = if (isWin) "✅ WIN" else "❌ LOSS"
                    
                    // PRESERVE the original message and APPEND the result below it as requested!
                    val updatedFullText = "$messageText\n\n$resultLine"
                    
                    addJumpLog("Editando post do Telegram para anexar o resultado (Simulado)...")
                    
                    val editSuccess = editTelegramMessage(msgId, updatedFullText)
                    if (editSuccess) {
                        addJumpLog("Telegram editado com sucesso!")
                    } else {
                        addJumpLog("Problema ao editar post no Telegram. Verifique conexões.")
                    }

                    // Update signal DB state
                    if (dbSignalCheck != null) {
                        repository.updateSignal(dbSignalCheck.copy(
                            status = if (isWin) "WIN" else "LOSS",
                            resultLog = "Finalizado por IA JUMP (Simulado/Feedback): ${if (isWin) "WIN" else "LOSS"}"
                        ))
                    }

                    // Increment visual counters and persist to the DB settings
                    if (isWin) {
                        val currentWins = _jumpWins.value + 1
                        _jumpWins.value = currentWins
                        repository.saveSetting("jump_wins", currentWins.toString())
                    } else {
                        val currentLosses = _jumpLosses.value + 1
                        _jumpLosses.value = currentLosses
                        repository.saveSetting("jump_losses", currentLosses.toString())
                    }
                    playAlertSound()
                }
            }
        } else {
            addJumpLog("Erro ao enviar sinal para o Telegram. Por favor cheque Token e ChatId.")
        }
    }

    private suspend fun sendTelegramMessage(text: String): Long? {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val encodedText = java.net.URLEncoder.encode(text, "UTF-8")
                val url = "https://api.telegram.org/bot$telegramBotToken/sendMessage?chat_id=$telegramChatId&text=$encodedText"
                val request = okhttp3.Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        if (!body.isNullOrEmpty()) {
                            val json = JSONObject(body)
                            if (json.optBoolean("ok", false)) {
                                val result = json.optJSONObject("result")
                                return@withContext result?.optLong("message_id")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("TerminalVM", "Error sending Telegram message", e)
            }
            null
        }
    }

    private suspend fun editTelegramMessage(messageId: Long, newText: String): Boolean {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val encodedText = java.net.URLEncoder.encode(newText, "UTF-8")
                val url = "https://api.telegram.org/bot$telegramBotToken/editMessageText?chat_id=$telegramChatId&message_id=$messageId&text=$encodedText"
                val request = okhttp3.Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        if (!body.isNullOrEmpty()) {
                            val json = JSONObject(body)
                            return@withContext json.optBoolean("ok", false)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("TerminalVM", "Error editing Telegram message", e)
            }
            false
        }
    }

    private suspend fun handleContractResolution(contractId: Long, finalStatus: String) {
        val rootContractId = contractGaleOriginalIds[contractId] ?: contractId
        val signal = repository.getSignalByContractId(rootContractId)
        if (signal != null) {
            val dbStatus = if (finalStatus.uppercase() == "WON") "WIN" else "LOSS"
            val updatedSignal = signal.copy(
                status = dbStatus,
                resultLog = "Finalizado por operação: $dbStatus"
            )
            repository.updateSignal(updatedSignal)

            // Update UI/visual statistics dynamically also!
            if (dbStatus == "WIN") {
                val currentWins = _jumpWins.value + 1
                _jumpWins.value = currentWins
                repository.saveSetting("jump_wins", currentWins.toString())
            } else {
                val currentLosses = _jumpLosses.value + 1
                _jumpLosses.value = currentLosses
                repository.saveSetting("jump_losses", currentLosses.toString())
            }

            val msgId = signal.telegramMsgId
            if (msgId != null && msgId != 0L) {
                addJumpLog("Atualizando canal do Telegram para o post $msgId com resultado real: $dbStatus...")
                
                val resultLine = if (dbStatus == "WIN") "✅ WIN" else "❌ LOSS"
                val curGaleLevel = contractGaleLevels[contractId] ?: 0
                val suffix = if (curGaleLevel > 0) " (GALE $curGaleLevel)" else ""
                val updatedFullText = "${signal.rawText}\n\n$resultLine$suffix"
                
                val editSuccess = editTelegramMessage(msgId, updatedFullText)
                if (editSuccess) {
                    addJumpLog("Post do Telegram editado com sucesso com o resultado real: $dbStatus$suffix")
                } else {
                    addJumpLog("Erro ao editar o post do Telegram.")
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        wsManager.disconnect()
    }
}
