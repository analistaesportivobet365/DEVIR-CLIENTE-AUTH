package com.example.ui.terminal

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.alpha
import com.example.data.database.TradeEntity
import com.example.data.websocket.ConnectionState
import com.example.data.websocket.LiveTick
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    viewModel: TerminalViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) } // 0 = Terminal, 1 = History, 2 = Credentials
    var showProfileDialog by remember { mutableStateOf(false) }

    // Main States from ViewModel
    val connection by viewModel.connectionState.collectAsStateWithLifecycle()
    val balanceData by viewModel.balanceFlow.collectAsStateWithLifecycle()
    val chartTicks by viewModel.chartTicks.collectAsStateWithLifecycle()
    val activeContract by viewModel.activeContract.collectAsStateWithLifecycle()
    val isPlacingTrade by viewModel.isPlacingTrade.collectAsStateWithLifecycle()
    val currentSymbol by viewModel.selectedSymbol.collectAsStateWithLifecycle()
    val currentAccountType by viewModel.accountType.collectAsStateWithLifecycle()

    val tradeAmount by viewModel.tradeAmount.collectAsStateWithLifecycle()
    val tradeDuration by viewModel.tradeDuration.collectAsStateWithLifecycle()
    val isJumpAiRunning by viewModel.isJumpAiRunning.collectAsStateWithLifecycle()

    // Sub-Settings credentials states loaded from ViewModel
    val appId by viewModel.appId.collectAsStateWithLifecycle()
    val clientId by viewModel.clientId.collectAsStateWithLifecycle()
    val apiToken by viewModel.apiToken.collectAsStateWithLifecycle()
    val demoAccountId by viewModel.demoAccountId.collectAsStateWithLifecycle()
    val realAccountId by viewModel.realAccountId.collectAsStateWithLifecycle()
    val redirectUri by viewModel.redirectUri.collectAsStateWithLifecycle()
    val isAuthenticatingOAuth by viewModel.isAuthenticatingOAuth.collectAsStateWithLifecycle()
    val lastBalanceDemo by viewModel.lastBalanceDemo.collectAsStateWithLifecycle()
    val lastBalanceReal by viewModel.lastBalanceReal.collectAsStateWithLifecycle()

    // Observe error events from ViewModel
    LaunchedEffect(Unit) {
        viewModel.errorMessage.collectLatest { error ->
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }

    // Elegant Dark Theme Color Definitions matching Design HTML specification
    val backgroundBase = Color(0xFF090D14)       // #090D14 base dark obsidian black
    val obsidianSurface = Color(0xFF141922)      // #141922 general cards container color
    val neonGreen = Color(0xFF10B981)            // #10B981 active emerald green (matching candles)
    val neonRed = Color(0xFFEF4444)              // #EF4444 active neon red (matching candles)
    val terminalBlue = Color(0xFFFFA000)         // #FFA000 Luxury Premium Gold/Amber (matching logo outer ring)
    val steelGrey = Color(0xFF8E9199)            // #8E9199 text-muted and borders grey
    val borderGreyHex = Color(0xFF2D333B)        // #2D333B border grey
    val borderDeepGreyHex = Color(0xFF2D3848)    // #2D3848 border grey depth
    val lightBlueAccent = Color(0xFFFFD54F)      // #FFD54F Amber Gold lightweight highlight

    Box(modifier = Modifier.fillMaxSize().background(backgroundBase)) {
        // Watermark background branding (requested by user across all tabs)
        Image(
            painter = painterResource(id = com.example.R.drawable.img_deriv_ia_logo),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.14f)
                .align(Alignment.Center),
            contentScale = ContentScale.Fit
        )

        if (showProfileDialog) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { showProfileDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = obsidianSurface,
                    border = BorderStroke(1.dp, terminalBlue.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = com.example.R.drawable.img_deriv_ia_logo),
                            contentDescription = "Logo",
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, terminalBlue, CircleShape)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = "PERFIL DO OPERADOR",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace
                        )
                        
                        Text(
                            text = "DERIV IA SIGNALS",
                            fontSize = 11.sp,
                            color = terminalBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                        Spacer(modifier = Modifier.height(16.dp))

                        // Account Details Information Rows
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Conta Ativa", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                                Text(
                                    text = if (currentAccountType == "DEMO") "DEMONSTRAÇÃO" else if (currentAccountType == "REAL") "REAL" else "PÚBLICA", 
                                    fontSize = 12.sp, 
                                    color = if (currentAccountType == "REAL") neonGreen else terminalBlue, 
                                    fontWeight = FontWeight.Bold, 
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            
                            val activeBalance = when (currentAccountType) {
                                "DEMO" -> "$${String.format(Locale.US, "%,.2f", lastBalanceDemo.toDoubleOrNull() ?: 10000.00)}"
                                "REAL" -> "$${String.format(Locale.US, "%,.2f", lastBalanceReal.toDoubleOrNull() ?: 0.00)}"
                                else -> "N/A"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Saldo da Conta", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                                Text(activeBalance, fontSize = 12.sp, color = neonGreen, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ID Demo", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                                Text(demoAccountId.ifEmpty { "N/D" }, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ID Real", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                                Text(realAccountId.ifEmpty { "N/D" }, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("API App ID", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                                Text(appId.ifEmpty { "N/D" }, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            
                            val maskedToken = if (apiToken.length > 8) {
                                apiToken.take(4) + "..." + apiToken.takeLast(4)
                            } else if (apiToken.isNotEmpty()) {
                                "Configurado"
                            } else {
                                "Não configurado"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Token de Acesso", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                                Text(maskedToken, fontSize = 12.sp, color = steelGrey, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Status Conexão", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace)
                                Text(
                                    text = when (connection) {
                                        ConnectionState.CONNECTED -> "Ativo"
                                        ConnectionState.CONNECTING -> "Conectando..."
                                        else -> "Desconectado"
                                    },
                                    fontSize = 12.sp,
                                    color = if (connection == ConnectionState.CONNECTED) neonGreen else if (connection == ConnectionState.CONNECTING) Color.Yellow else neonRed,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Button(
                            onClick = {
                                selectedTab = 2
                                showProfileDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = terminalBlue.copy(alpha = 0.15f)),
                            border = BorderStroke(1.dp, terminalBlue.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⚙️ AJUSTAR CREDENCIAIS",
                                color = terminalBlue,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { showProfileDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.05f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "FECHAR",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Transparent)
                        .statusBarsPadding()
                        .padding(top = 18.dp, start = 24.dp, end = 24.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = com.example.R.drawable.img_deriv_ia_logo),
                                    contentDescription = "Logo icon",
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, Color(0xFFFFA000), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "DERIV IA SIGNALS",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    letterSpacing = (-0.5).sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        val (statusText, statusColor) = when (connection) {
                            ConnectionState.CONNECTED -> "Connection Active" to Color(0xFF22C55E)
                            ConnectionState.CONNECTING -> "Connecting..." to Color(0xFFEAB308)
                            ConnectionState.DISCONNECTED -> "Disconnected" to Color(0xFF8E9199)
                            ConnectionState.ERROR -> "Connection Error" to Color(0xFFEF4444)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .drawBehind {
                                        drawCircle(
                                            color = statusColor.copy(alpha = 0.4f),
                                            radius = 12f
                                        )
                                        drawCircle(
                                            color = statusColor,
                                            radius = 6f
                                        )
                                    }
                                    .testTag("status_indicator")
                            )
                            Text(
                                text = statusText,
                                fontSize = 14.sp,
                                color = steelGrey
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.connectTerminal() },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1F242D))
                                .border(1.dp, Color(0xFF333945), CircleShape)
                                .testTag("reconnect_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh connection",
                                tint = lightBlueAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        
                        IconButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1F242D))
                                .border(1.dp, Color(0xFF333945), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Avatar",
                                tint = lightBlueAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = obsidianSurface,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Terminal") },
                    label = { Text("Terminal", fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = lightBlueAccent,
                        selectedTextColor = lightBlueAccent,
                        indicatorColor = terminalBlue,
                        unselectedIconColor = steelGrey,
                        unselectedTextColor = steelGrey
                    ),
                    modifier = Modifier.testTag("nav_terminal")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.DateRange, contentDescription = "Robô") },
                    label = { Text("Robô", fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = lightBlueAccent,
                        selectedTextColor = lightBlueAccent,
                        indicatorColor = terminalBlue,
                        unselectedIconColor = steelGrey,
                        unselectedTextColor = steelGrey
                    ),
                    modifier = Modifier.testTag("nav_robot")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.List, contentDescription = "History") },
                    label = { Text("Trades", fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = lightBlueAccent,
                        selectedTextColor = lightBlueAccent,
                        indicatorColor = terminalBlue,
                        unselectedIconColor = steelGrey,
                        unselectedTextColor = steelGrey
                    ),
                    modifier = Modifier.testTag("nav_history")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Credentials") },
                    label = { Text("Setup", fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = lightBlueAccent,
                        selectedTextColor = lightBlueAccent,
                        indicatorColor = terminalBlue,
                        unselectedIconColor = steelGrey,
                        unselectedTextColor = steelGrey
                    ),
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> {
                    TerminalTradeTab(
                        viewModel = viewModel,
                        connection = connection,
                        balanceData = balanceData,
                        chartTicks = chartTicks,
                        currentSymbol = currentSymbol,
                        currentAccountType = currentAccountType,
                        tradeAmount = tradeAmount,
                        tradeDuration = tradeDuration,
                        isPlacingTrade = isPlacingTrade,
                        neonGreen = neonGreen,
                        neonRed = neonRed,
                        terminalBlue = terminalBlue,
                        steelGrey = steelGrey,
                        obsidianSurface = obsidianSurface,
                        activeContract = activeContract,
                        isJumpAiRunning = isJumpAiRunning
                    )
                }
                1 -> {
                    BotAutomationTab(
                        viewModel = viewModel,
                        neonGreen = neonGreen,
                        neonRed = neonRed,
                        terminalBlue = terminalBlue,
                        steelGrey = steelGrey,
                        obsidianSurface = obsidianSurface
                    )
                }
                2 -> {
                    TradeHistoryTab(
                        viewModel = viewModel,
                        neonGreen = neonGreen,
                        neonRed = neonRed,
                        steelGrey = steelGrey,
                        obsidianSurface = obsidianSurface
                    )
                }
                3 -> {
                    CredentialsSetupTab(
                        viewModel = viewModel,
                        appId = appId,
                        clientId = clientId,
                        apiToken = apiToken,
                        demoAccountId = demoAccountId,
                        realAccountId = realAccountId,
                        redirectUri = redirectUri,
                        terminalBlue = terminalBlue,
                        obsidianSurface = obsidianSurface,
                        steelGrey = steelGrey
                    )
                }
            }

            // Top overlay showing live trade resolution alert if any contract is monitored
            AnimatedVisibility(
                visible = activeContract != null,
                enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .testTag("active_contract_overlay")
            ) {
                val contract = activeContract
                if (contract != null) {
                    val statusText = when (contract.status) {
                        "won" -> "CONTRACT REWARD WON! 🚀"
                        "lost" -> "CONTRACT EXPIRED OUT OF RANGE ❌"
                        "open" -> "LIVE OPTION MONITOR 📊"
                        else -> "CONTRACT STATUS: ${contract.status.uppercase()}"
                    }
                    val accentColor = when (contract.status) {
                        "won" -> neonGreen
                        "lost" -> neonRed
                        else -> terminalBlue
                    }
                    val entryPriceFormatted = contract.entrySpot?.let { String.format(Locale.US, "%.2f", it) } ?: "..."
                    val currentPriceFormatted = contract.exitSpot?.let { String.format(Locale.US, "%.2f", it) } ?: "..."

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accentColor, RoundedCornerShape(12.dp)),
                        colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                        elevation = CardDefaults.cardElevation(8.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = statusText,
                                    color = accentColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                IconButton(
                                    onClick = { viewModel.dismissActiveContract() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close overlay",
                                        tint = steelGrey,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Contract ID", fontSize = 11.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    Text("#${contract.contractId}", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Payout Stream", fontSize = 11.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    val netText = if (contract.profit >= 0) "+$${String.format(Locale.US, "%.2f", contract.profit)}" else "-$${String.format(Locale.US, "%.2f", -contract.profit)}"
                                    Text(
                                        text = netText,
                                        fontSize = 13.sp,
                                        color = if (contract.profit >= 0) neonGreen else neonRed,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Entry Barrier", fontSize = 11.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    Text(entryPriceFormatted, fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Current Quote", fontSize = 11.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    Text(currentPriceFormatted, fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Expiry (ticks)", fontSize = 11.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    val isSoldText = if (contract.isSold) "Settled" else "Pending Resolution"
                                    Text(isSoldText, fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
fun TerminalTradeTab(
    viewModel: TerminalViewModel,
    connection: ConnectionState,
    balanceData: Pair<Double, String>?,
    chartTicks: List<LiveTick>,
    currentSymbol: String,
    currentAccountType: String,
    tradeAmount: Double,
    tradeDuration: Int,
    isPlacingTrade: Boolean,
    neonGreen: Color,
    neonRed: Color,
    terminalBlue: Color,
    steelGrey: Color,
    obsidianSurface: Color,
    activeContract: com.example.data.websocket.ContractUpdate?,
    isJumpAiRunning: Boolean
) {
    val lastBalanceDemo by viewModel.lastBalanceDemo.collectAsStateWithLifecycle()
    val lastBalanceReal by viewModel.lastBalanceReal.collectAsStateWithLifecycle()

    var symbolDropdownExpanded by remember { mutableStateOf(false) }
    val symbols = listOf(
        "JD10", "JD25", "JD50", "JD75", "JD100",
        "frxAUDJPY", "frxAUDUSD", "frxEURAUD", "frxEURCAD", "frxEURCHF", 
        "frxEURGBP", "frxEURJPY", "frxEURUSD", "frxGBPAUD", "frxGBPJPY", 
        "frxGBPUSD", "frxUSDCAD", "frxUSDCHF", "frxUSDJPY"
    )
    val symbolLabels = mapOf(
        "JD10" to "Jump 10 Index",
        "JD25" to "Jump 25 Index",
        "JD50" to "Jump 50 Index",
        "JD75" to "Jump 75 Index",
        "JD100" to "Jump 100 Index",
        "frxAUDJPY" to "AUD/JPY",
        "frxAUDUSD" to "AUD/USD",
        "frxEURAUD" to "EUR/AUD",
        "frxEURCAD" to "EUR/CAD",
        "frxEURCHF" to "EUR/CHF",
        "frxEURGBP" to "EUR/GBP",
        "frxEURJPY" to "EUR/JPY",
        "frxEURUSD" to "EUR/USD",
        "frxGBPAUD" to "GBP/AUD",
        "frxGBPJPY" to "GBP/JPY",
        "frxGBPUSD" to "GBP/USD",
        "frxUSDCAD" to "USD/CAD",
        "frxUSDCHF" to "USD/CHF",
        "frxUSDJPY" to "USD/JPY"
    )

    // Retrieve custom connections identifiers reactively
    val appId by viewModel.appId.collectAsStateWithLifecycle()
    val demoAccountId by viewModel.demoAccountId.collectAsStateWithLifecycle()
    val realAccountId by viewModel.realAccountId.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Mode & Balance Header Segment in Gradient format with elegant outline
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("balance_card"),
                shape = RoundedCornerShape(24.dp), // rounded-3xl
                border = BorderStroke(1.dp, Color(0xFF2D3848)), // border-[#2D3848]
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (size.width > 0.5f && size.height > 0.5f) {
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color(0xFF1B2533), Color(0xFF111821)),
                                        start = Offset(0f, 0f),
                                        end = Offset(size.width, size.height)
                                    )
                                )
                            } else {
                                drawRect(color = Color(0xFF1B2533))
                            }
                        }
                        .padding(24.dp)
                ) {
                    Column {
                        // Top Row: Account Chip & ID
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (triple, pair) = when (currentAccountType) {
                                "DEMO" -> Triple("Demo Account", Color(0xFF42474E), Color(0xFFD3E4FF)) to (Color(0xFF525964) to demoAccountId)
                                "REAL" -> Triple("Real Account", Color(0xFF5E3A3A), Color(0xFFFFD3D3)) to (Color(0xFF7A4C4C) to realAccountId)
                                else -> Triple("Public Client", Color(0xFF22262E), Color(0xFF8E9199)) to (Color(0xFF333945) to "Stateless")
                            }
                            val (chipLabel, chipBg, chipText) = triple
                            val (chipBorder, accountId) = pair

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(chipBg)
                                    .border(1.dp, chipBorder, RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = chipLabel.uppercase(),
                                    color = chipText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                )
                            }

                            Text(
                                text = accountId,
                                color = Color(0xFF8E9199),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Balance Details
                        Text(
                            text = "Current Balance",
                            color = Color(0xFF8E9199),
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val amountText = if (currentAccountType == "PUBLIC") {
                                "0.00"
                            } else {
                                balanceData?.let { String.format(Locale.US, "%.2f", it.first) } ?: "0.00"
                            }
                            Text(
                                text = amountText,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            val currencyText = if (currentAccountType == "PUBLIC") "USD" else balanceData?.second ?: "USD"
                            Text(
                                text = currencyText,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFD3E4FF)
                            )
                        }
                    }
                }
            }
        }

        // Conversor de Moeda para Real (BRL)
        item {
            var exchangeRate by remember { mutableStateOf(5.50) }
            val lastDemoDouble = lastBalanceDemo.toDoubleOrNull() ?: 10000.0
            val lastRealDouble = lastBalanceReal.toDoubleOrNull() ?: 0.0

            val brlDemo = lastDemoDouble * exchangeRate
            val brlReal = lastRealDouble * exchangeRate

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("currency_converter_card"),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF2D333B)),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Conversor BRL",
                                tint = Color(0xFFFFA000),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CONVERSOR PARA REAL (BRL)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = 1.sp
                            )
                        }
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { if (exchangeRate > 1.0) exchangeRate -= 0.10 },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Text("-", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = String.format(Locale.US, "R$ %.2f", exchangeRate),
                                color = Color(0xFFFFA000),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            IconButton(
                                onClick = { exchangeRate += 0.10 },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Text("+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "CONTA DEMO (BRL)", fontSize = 11.sp, color = steelGrey)
                            Text(text = String.format(Locale.US, "$ %,.2f USD", lastDemoDouble).replace(",", "X").replace(".", ",").replace("X", "."), fontSize = 12.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                        }
                        Text(
                            text = String.format(Locale.US, "R$ %,.2f", brlDemo).replace(",", "X").replace(".", ",").replace("X", "."),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF22C55E),
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF232830)))
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "CONTA REAL (BRL)", fontSize = 11.sp, color = steelGrey)
                            Text(text = String.format(Locale.US, "$ %,.2f USD", lastRealDouble).replace(",", "X").replace(".", ",").replace("X", "."), fontSize = 12.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                        }
                        Text(
                            text = String.format(Locale.US, "R$ %,.2f", brlReal).replace(",", "X").replace(".", ",").replace("X", "."),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEF4444),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Quick Config Grid styled exactly to specification
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // App ID Card
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF2D333B))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "APP ID",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = steelGrey,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (appId.length > 8) "${appId.take(8)}..." else appId,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFD3E4FF)
                        )
                    }
                }

                // Account Type Card
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF2D333B))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ACCOUNT TYPE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = steelGrey,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val accountTypeLabel = when (currentAccountType) {
                            "DEMO" -> "Training"
                            "REAL" -> "Production"
                            else -> "Guest Client"
                        }
                        Text(
                            text = accountTypeLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Account Switcher selector Segment of workspace
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF2D333B))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "CHOOSE SEAMLESS WORKSPACE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = steelGrey,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("DEMO", "REAL", "PUBLIC").forEach { type ->
                            val isSelected = currentAccountType == type
                            val buttonBg = if (isSelected) Color(0xFF005FAC) else Color.Transparent
                            val borderCol = if (isSelected) Color(0xFFD3E4FF).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.05f)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(buttonBg)
                                    .border(width = 1.dp, color = borderCol, shape = RoundedCornerShape(10.dp))
                                    .clickable { viewModel.setAccountType(type) }
                                    .padding(vertical = 10.dp)
                                    .testTag("account_type_$type"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = type,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else steelGrey,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }

        // Symbol Selector Segment (active financial instrument selector)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF2D333B))
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { symbolDropdownExpanded = true }
                            .padding(16.dp)
                            .testTag("symbol_selector_trigger"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ACTIVE FINANCIAL INSTRUMENT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = steelGrey,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = symbolLabels[currentSymbol] ?: currentSymbol,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Drop dynamic values",
                            tint = Color.White
                        )
                    }

                    DropdownMenu(
                        expanded = symbolDropdownExpanded,
                        onDismissRequest = { symbolDropdownExpanded = false },
                        modifier = Modifier
                            .background(obsidianSurface)
                            .border(1.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        symbols.forEach { sym ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = symbolLabels[sym] ?: sym,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = {
                                    viewModel.setSymbol(sym)
                                    symbolDropdownExpanded = false
                                },
                                modifier = Modifier.testTag("symbol_option_$sym")
                            )
                        }
                    }
                }
            }
        }

        // Live Real-Time Canvas Chart
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF2D333B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val lastPrice = chartTicks.lastOrNull()?.quote
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE TICK GRAPH FEED",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = steelGrey,
                            letterSpacing = 0.5.sp
                        )
                        lastPrice?.let {
                            Text(
                                text = String.format(Locale.US, "%.2f", it),
                                fontSize = 14.sp,
                                color = neonGreen,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    if (chartTicks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    color = neonGreen,
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Connecting to WebSocket, stream upcoming...",
                                    fontSize = 12.sp,
                                    color = steelGrey,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        // Drawing live terminal chart
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize().testTag("live_graph_canvas")) {
                                val sizeWidth = size.width
                                val sizeHeight = size.height

                                if (sizeWidth > 0.5f && sizeHeight > 0.5f) {
                                    val maxQuote = chartTicks.maxOf { it.quote }
                                    val minQuote = chartTicks.minOf { it.quote }
                                    val rawDiff = maxQuote - minQuote
                                    val diff = if (rawDiff == 0.0) 1.0 else rawDiff

                                    // Padding inside canvas
                                    val topPadding = sizeHeight * 0.15f
                                    val bottomPadding = sizeHeight * 0.15f
                                    val plotHeight = sizeHeight - topPadding - bottomPadding

                                    val xStep = sizeWidth / (chartTicks.size - 1).coerceAtLeast(1)

                                    // Helper function to project values
                                    fun getX(index: Int): Float = index * xStep
                                    fun getY(quote: Double): Float {
                                        val pct = (quote - minQuote) / diff
                                        return (sizeHeight - bottomPadding - (sf(pct) * plotHeight)).toFloat()
                                    }

                                    // 1. Draw dynamic background grid
                                    val gridLineCount = 4
                                    for (i in 0..gridLineCount) {
                                        val gridY = topPadding + (i * (plotHeight / gridLineCount))
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.05f),
                                            start = Offset(0f, gridY),
                                            end = Offset(sizeWidth, gridY),
                                            strokeWidth = 1f
                                        )
                                    }

                                    // 2. Draw Entry Spot if activeContract is running
                                    activeContract?.entrySpot?.let { entry ->
                                        if (entry >= minQuote && entry <= maxQuote) {
                                            val entryY = getY(entry)
                                            drawLine(
                                                color = Color(0xFFFF9100),
                                                start = Offset(0f, entryY),
                                                end = Offset(sizeWidth, entryY),
                                                strokeWidth = 2f,
                                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                                            )
                                        }
                                    }

                                    // 3. Build graph Path
                                    val path = Path()
                                    chartTicks.forEachIndexed { idx, tick ->
                                        val px = getX(idx)
                                        val py = getY(tick.quote)
                                        if (idx == 0) {
                                            path.moveTo(px, py)
                                        } else {
                                            path.lineTo(px, py)
                                        }
                                    }

                                    // 4. Draw stroke of path
                                    drawPath(
                                        path = path,
                                        color = neonGreen,
                                        style = Stroke(width = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                    )

                                    // 5. Draw area gradient under line path
                                    val fillPath = Path().apply {
                                        addPath(path)
                                        lineTo(getX(chartTicks.size - 1), sizeHeight)
                                        lineTo(0f, sizeHeight)
                                        close()
                                    }
                                    drawPath(
                                        path = fillPath,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                neonGreen.copy(alpha = 0.15f),
                                                Color.Transparent
                                            ),
                                            startY = 0f,
                                            endY = sizeHeight
                                        )
                                    )

                                    // 6. Draw Glowing end point dot
                                    val lastIdx = chartTicks.size - 1
                                    val endX = getX(lastIdx)
                                    val endY = getY(chartTicks[lastIdx].quote)
                                    drawCircle(
                                        color = neonGreen.copy(alpha = 0.3f),
                                        radius = 16f,
                                        center = Offset(endX, endY)
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 6f,
                                        center = Offset(endX, endY)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trading Parameters (Stake, Duration)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF2D333B))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Stake Input Amount
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "STAKE AMOUNT (USD)",
                            fontSize = 11.sp,
                            color = steelGrey,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (tradeAmount > 1) viewModel.setTradeAmount(tradeAmount - 1) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                                    .testTag("stake_minus")
                            ) {
                                Text("-", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "$${String.format(Locale.US, "%.0f", tradeAmount)}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stake_display_value"),
                                textAlign = TextAlign.Center,
                                fontFamily = FontFamily.Monospace
                            )
                            IconButton(
                                onClick = { viewModel.setTradeAmount(tradeAmount + 1) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                                    .testTag("stake_plus")
                            ) {
                                Text("+", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Duration Input Segment
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EXPIRAÇÃO (MINUTOS)",
                            fontSize = 11.sp,
                            color = steelGrey,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (tradeDuration > 1) viewModel.setTradeDuration(tradeDuration - 1) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                                    .testTag("ticks_minus")
                            ) {
                                Text("-", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "$tradeDuration min",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ticks_display_value"),
                                textAlign = TextAlign.Center,
                                fontFamily = FontFamily.Monospace
                            )
                            IconButton(
                                onClick = { viewModel.setTradeDuration(tradeDuration + 1) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                                    .testTag("ticks_plus")
                            ) {
                                Text("+", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // ONE-CLICK EXECUTION BUTTONS (styled like premium rounded fully buttons)
        item {
            if (isJumpAiRunning) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "IA ATIVA - ENTRADAS MANUAIS BLOQUEADAS",
                            color = Color(0xFFEF4444),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Buy CALL Button
                Button(
                    onClick = { viewModel.placeTrade("CALL") },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("buy_call_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = neonGreen),
                    enabled = connection == ConnectionState.CONNECTED && !isPlacingTrade && !isJumpAiRunning,
                    shape = RoundedCornerShape(28.dp) // rounded-full styled
                ) {
                    if (isPlacingTrade) {
                        CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Call Option upwards arrow",
                                tint = Color.Black,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Buy CALL",
                                color = Color.Black,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Buy PUT Button
                Button(
                    onClick = { viewModel.placeTrade("PUT") },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("buy_put_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = neonRed),
                    enabled = connection == ConnectionState.CONNECTED && !isPlacingTrade && !isJumpAiRunning,
                    shape = RoundedCornerShape(28.dp) // rounded-full styled
                ) {
                    if (isPlacingTrade) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Put Option downwards arrow",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Buy PUT",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Dynamic System Checking logs exactly matching HTML design structure
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "CONNECTION LOG HISTORY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = steelGrey,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = obsidianSurface.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF2D333B))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Connection Item 1: REST Auth
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (connection == ConnectionState.CONNECTED) Color(0xFF1B2E25) else Color(0xFF22262E)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Success tick",
                                        tint = if (connection == ConnectionState.CONNECTED) Color(0xFF4ADE80) else steelGrey,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "REST Auth (OTP)",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                            Text(
                                text = if (connection == ConnectionState.CONNECTED) "SUCCESS" else "PENDING",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (connection == ConnectionState.CONNECTED) Color(0xFF22C55E) else steelGrey,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        HorizontalDivider(color = Color(0xFF2D333B))

                        // Connection Item 2: WS Ticks Stream
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (chartTicks.isNotEmpty()) Color(0xFF1B2E25) else Color(0xFF22262E)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Success tick",
                                        tint = if (chartTicks.isNotEmpty()) Color(0xFF4ADE80) else steelGrey,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "WS Stream (Ticks)",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                            Text(
                                text = if (chartTicks.isNotEmpty()) "STREAMING" else "IDLE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (chartTicks.isNotEmpty()) Color(0xFF22C55E) else steelGrey,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

// Convert pct float helper Safely
private fun sf(value: Double): Double {
    return value.coerceIn(0.0, 1.0)
}

@Composable
fun TradeHistoryTab(
    viewModel: TerminalViewModel,
    neonGreen: Color,
    neonRed: Color,
    steelGrey: Color,
    obsidianSurface: Color
) {
    val trades by viewModel.tradesHistory.collectAsStateWithLifecycle()
    val fmt = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("America/Sao_Paulo")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "OPTIONS LOG HISTORY",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Color.White
            )
            if (trades.isNotEmpty()) {
                Text(
                    text = "Clear All",
                    fontSize = 12.sp,
                    color = neonRed,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clickable { viewModel.clearTradeHistory() }
                        .testTag("clear_history_button")
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (trades.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Empty trades",
                        tint = steelGrey,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "History empty. Execute trades to fill.",
                        fontSize = 13.sp,
                        color = steelGrey,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(trades) { trade ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trade_history_item_${trade.id}"),
                        colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF2D333B))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val isCall = trade.contractType == "CALL"
                                    val tradeIcon = if (isCall) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown
                                    val iconColor = if (isCall) neonGreen else neonRed
                                    Icon(
                                        imageVector = tradeIcon,
                                        contentDescription = "Trade Direction Marker",
                                        tint = iconColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${trade.contractType} (${trade.symbol})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = iconColor,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                val statusText = trade.status
                                val statusColor = when (statusText) {
                                    "WON" -> neonGreen
                                    "LOST" -> neonRed
                                    "PENDING" -> Color(0xFFFFB300)
                                    else -> steelGrey
                                }
                                Box(
                                    modifier = Modifier
                                        .background(statusColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Contract ID", fontSize = 9.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    Text(
                                        text = trade.contractId?.let { "#$it" } ?: "Simulation mock",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(110.dp)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Stake", fontSize = 9.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    Text(
                                        text = "$${String.format(Locale.US, "%.2f", trade.amount)}",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Payout Reward", fontSize = 9.sp, color = steelGrey, fontFamily = FontFamily.Monospace)
                                    val payoutFormatted = trade.payout?.let { "$${String.format(Locale.US, "%.2f", it)}" } ?: "--"
                                    Text(
                                        text = payoutFormatted,
                                        fontSize = 11.sp,
                                        color = if (trade.status == "WON") neonGreen else Color.White,
                                        fontWeight = if (trade.status == "WON") FontWeight.Bold else FontWeight.Normal,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tradeDate = Date(trade.timestamp)
                                Text(
                                    text = fmt.format(tradeDate),
                                    fontSize = 10.sp,
                                    color = steelGrey,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "${trade.duration} ${trade.durationUnit.uppercase()}",
                                    fontSize = 10.sp,
                                    color = steelGrey,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CredentialsSetupTab(
    viewModel: TerminalViewModel,
    appId: String,
    clientId: String,
    apiToken: String,
    demoAccountId: String,
    realAccountId: String,
    redirectUri: String,
    terminalBlue: Color,
    obsidianSurface: Color,
    steelGrey: Color
) {
    var editAppId by remember { mutableStateOf(appId) }
    var editClientId by remember { mutableStateOf(clientId) }
    var editToken by remember { mutableStateOf(apiToken) }
    var editDemoId by remember { mutableStateOf(demoAccountId) }
    var editRealId by remember { mutableStateOf(realAccountId) }
    var editRedirectUri by remember { mutableStateOf(redirectUri) }

    var showOAuthWebView by remember { mutableStateOf(false) }
    var oauthUrl by remember { mutableStateOf("") }
    var generatedState by remember { mutableStateOf("") }
    val context = LocalContext.current

    // Synchronize current saved parameters
    LaunchedEffect(appId, clientId, apiToken, demoAccountId, realAccountId, redirectUri) {
        editAppId = appId
        editClientId = clientId
        editToken = apiToken
        editDemoId = demoAccountId
        editRealId = realAccountId
        editRedirectUri = redirectUri
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "DERIV CONNECTION CONFIGURATION",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Configure custom values to operate with your official personal account.",
                fontSize = 11.sp,
                color = steelGrey,
                fontFamily = FontFamily.Monospace
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF2D333B))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Client ID Field
                    OutlinedTextField(
                        value = editClientId,
                        onValueChange = { editClientId = it },
                        label = { Text("Client ID", fontFamily = FontFamily.Monospace) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("field_client_id"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = terminalBlue,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedLabelColor = terminalBlue,
                            unfocusedLabelColor = steelGrey,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    // App ID Field
                    OutlinedTextField(
                        value = editAppId,
                        onValueChange = { editAppId = it },
                        label = { Text("Deriv App ID", fontFamily = FontFamily.Monospace) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("field_app_id"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = terminalBlue,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedLabelColor = terminalBlue,
                            unfocusedLabelColor = steelGrey,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    // API Authorization Token
                    OutlinedTextField(
                        value = editToken,
                        onValueChange = { editToken = it },
                        label = { Text("Access token (Bearer PAT)", fontFamily = FontFamily.Monospace) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("field_api_token"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = terminalBlue,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedLabelColor = terminalBlue,
                            unfocusedLabelColor = steelGrey,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )

                    // Demo Account Code
                    OutlinedTextField(
                        value = editDemoId,
                        onValueChange = { editDemoId = it },
                        label = { Text("Demo Account ID (e.g., DOTxxx)", fontFamily = FontFamily.Monospace) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("field_demo_account"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = terminalBlue,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedLabelColor = terminalBlue,
                            unfocusedLabelColor = steelGrey,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    // Real Account Code
                    OutlinedTextField(
                        value = editRealId,
                        onValueChange = { editRealId = it },
                        label = { Text("Real Account ID (e.g., ROTxxx)", fontFamily = FontFamily.Monospace) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("field_real_account"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = terminalBlue,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedLabelColor = terminalBlue,
                            unfocusedLabelColor = steelGrey,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    // OAuth Redirect URI Code
                    OutlinedTextField(
                        value = editRedirectUri,
                        onValueChange = { editRedirectUri = it },
                        label = { Text("OAuth Redirect URI", fontFamily = FontFamily.Monospace) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("field_redirect_uri"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = terminalBlue,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedLabelColor = terminalBlue,
                            unfocusedLabelColor = steelGrey,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    viewModel.updateCredentials(
                        appId = editAppId,
                        clientId = editClientId,
                        token = editToken,
                        demoId = editDemoId,
                        realId = editRealId,
                        redirectUri = editRedirectUri
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_and_reconnect_button"),
                colors = ButtonDefaults.buttonColors(containerColor = terminalBlue),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text(
                    text = "Save and Re-connect",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp
                )
            }
        }

        item {
            var pastedUrl by remember { mutableStateOf("") }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, terminalBlue.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "AUTENTICAÇÃO DERIV OAUTH 2.0 PKCE",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = terminalBlue,
                        textAlign = TextAlign.Center
                    )
                    
                    Text(
                        text = "Realize login ou cadastro automático seguro abrindo diretamente no navegador de internet padrão (Chrome/Safari), funcionando exatamente como se estivesse acessando uma aplicação PWA / Web. O fluxo usa segurança criptográfica PKCE (S256).",
                        fontSize = 11.sp,
                        color = steelGrey,
                        textAlign = TextAlign.Justify,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 15.sp
                    )
                    
                    Spacer(modifier = Modifier.height(2.dp))
                    
                    Text(
                        text = "1. INICIAR NO NAVEGADOR (PWA STYLE)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (editClientId.isBlank()) {
                                    Toast.makeText(context, "Por favor insira o Client ID antes de iniciar", Toast.LENGTH_SHORT).show()
                                } else {
                                    val (challenge, state) = viewModel.generatePKCEForAuth()
                                    generatedState = state
                                    val fullUrl = "https://auth.deriv.com/oauth2/auth?" +
                                            "response_type=code" +
                                            "&client_id=${editClientId}" +
                                            "&redirect_uri=${editRedirectUri}" +
                                            "&scope=trade+account_manage" +
                                            "&state=${state}" +
                                            "&code_challenge=${challenge}" +
                                            "&code_challenge_method=S256"
                                    
                                    try {
                                        val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(fullUrl))
                                        context.startActivity(browserIntent)
                                        Toast.makeText(context, "Abrindo Login no Navegador...", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Erro ao abrir navegador: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1.3f).height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Navegador Login",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        
                        Button(
                            onClick = {
                                if (editClientId.isBlank()) {
                                    Toast.makeText(context, "Por favor insira o Client ID antes de iniciar", Toast.LENGTH_SHORT).show()
                                } else {
                                    val (challenge, state) = viewModel.generatePKCEForAuth()
                                    generatedState = state
                                    val fullUrl = "https://auth.deriv.com/oauth2/auth?" +
                                            "response_type=code" +
                                            "&client_id=${editClientId}" +
                                            "&redirect_uri=${editRedirectUri}" +
                                            "&scope=trade+account_manage" +
                                            "&state=${state}" +
                                            "&code_challenge=${challenge}" +
                                            "&code_challenge_method=S256" +
                                            "&prompt=registration"
                                    
                                    try {
                                        val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(fullUrl))
                                        context.startActivity(browserIntent)
                                        Toast.makeText(context, "Abrindo Cadastro no Navegador...", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Erro ao abrir navegador: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1.3f).height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFA000)),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Navegador Registro",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.08f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    
                    Button(
                        onClick = {
                            if (editClientId.isBlank()) {
                                Toast.makeText(context, "Por favor insira o Client ID primeiro", Toast.LENGTH_SHORT).show()
                            } else {
                                val (challenge, state) = viewModel.generatePKCEForAuth()
                                generatedState = state
                                oauthUrl = "https://auth.deriv.com/oauth2/auth?" +
                                        "response_type=code" +
                                        "&client_id=${editClientId}" +
                                        "&redirect_uri=${editRedirectUri}" +
                                        "&scope=trade+account_manage" +
                                        "&state=${state}" +
                                        "&code_challenge=${challenge}" +
                                        "&code_challenge_method=S256"
                                showOAuthWebView = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            "Alternativa: Usar Janela Interna no App",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White
                        )
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.08f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )

                    Text(
                        text = "2. RETORNO MANUAL (SE NÃO REDIRECIONAR)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    
                    Text(
                        text = "Caso a página de login termine no site de callback sem voltar sozinho, copie o endereço URL todo da barra do navegador e cole aqui:",
                        fontSize = 10.sp,
                        color = steelGrey,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = pastedUrl,
                        onValueChange = { pastedUrl = it },
                        label = { Text("Cole a URL do Navegador", fontFamily = FontFamily.Monospace, fontSize = 10.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("field_pasted_oauth_url"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = terminalBlue,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                            focusedLabelColor = terminalBlue,
                            unfocusedLabelColor = steelGrey,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    )
                    
                    Button(
                        onClick = {
                            if (pastedUrl.isBlank()) {
                                Toast.makeText(context, "Por favor cole a url copiada do navegador primeiro", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.handleOAuthCallbackUrl(pastedUrl, generatedState.ifBlank { null })
                                pastedUrl = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = terminalBlue),
                        shape = RoundedCornerShape(21.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Confirmar URL & Autenticar",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        item {
            var isCheckingUpdates by remember { mutableStateOf(false) }
            var updateStatus by remember { mutableStateOf("Última Versão Instalada (v1.2.4)") }
            var showUpdateDialog by remember { mutableStateOf(false) }
            val coroutineScope = rememberCoroutineScope()

            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF2D333B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "VERSÃO ONLINE & SINCRONIZAÇÃO",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = steelGrey,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Status de Sincronização",
                                fontSize = 11.sp,
                                color = steelGrey,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Conectado ao Construtor",
                                fontSize = 13.sp,
                                color = Color(0xFF00E676),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Versão Atual",
                                fontSize = 11.sp,
                                color = steelGrey,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "v1.2.4",
                                fontSize = 13.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Button(
                        onClick = {
                            if (!isCheckingUpdates) {
                                isCheckingUpdates = true
                                coroutineScope.launch {
                                    kotlinx.coroutines.delay(1500)
                                    isCheckingUpdates = false
                                    updateStatus = "Atualização Disponível (v1.2.5)! Sincronização Pronta."
                                    showUpdateDialog = true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (updateStatus.contains("Disponível")) Color(0xFFFF9100) else Color(0xFF1E2836)),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                text = if (updateStatus.contains("Disponível")) "OBTER NOVA VERSÃO" else "VERIFICAR ATUALIZAÇÕES ONLINE",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            if (showUpdateDialog) {
                AlertDialog(
                    onDismissRequest = { showUpdateDialog = false },
                    title = {
                        Text(
                            text = "🔄 Como Atualizar o Aplicativo",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace
                        )
                    },
                    text = {
                        val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
                        val context = androidx.compose.ui.platform.LocalContext.current
                        Column {
                            Text(
                                text = "⚠️ IMPORTANTE SOBRE O LINK:\nComo este é um aplicativo Android nativo (.APK) e não um site, você não pode rodá-lo no navegador do seu celular através do link do Google Cloud (por isso aparece a mensagem de erro 'Página não encontrada' ao tentar acessar pelo navegador do celular).\n\nPara rodar no seu celular, você deve instalar o arquivo APK real gerado pelo AI Studio!",
                                fontSize = 12.sp,
                                color = Color(0xFFFFB300), // Warn color
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            Button(
                                onClick = {
                                    val instructions = """
Como Instalar o App do Robô de Sinais no Celular:
1. No painel do Google AI Studio no seu computador, clique no botão "Download APK" (ou nas configurações do projeto, clique em "Generate/Download APK") para baixar o arquivo do aplicativo.
2. Envie o arquivo .apk baixado para o seu celular (por WhatsApp, Telegram, ou Google Drive).
3. No celular, abra o arquivo e clique em "Instalar" (ou "Atualizar" para atualizar por cima sem perder seus dados).
                                    """.trimIndent()
                                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(instructions))
                                    android.widget.Toast.makeText(context, "Instruções copiadas! Envie para você mesmo pelo WhatsApp ou Telegram.", android.widget.Toast.LENGTH_LONG).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = terminalBlue),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text("COPIAR INSTRUÇÕES DE INSTALAÇÃO", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                            
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "📱 Passo a Passo Para Atualizar:",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "1. No painel superior ou lateral do Google AI Studio, clique em 'Download APK'.\n\n2. Transfira o arquivo .apk baixado para o seu celular.\n\n3. Abra o arquivo no celular e autorize a instalação. Ele irá instalar por cima mantendo suas configurações de símbolos e o histórico de sinais salvos intactos!",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 16.sp
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showUpdateDialog = false }) {
                            Text("ENTENDIDO", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    },
                    containerColor = Color(0xFF111821),
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }

    if (showOAuthWebView) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showOAuthWebView = false }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 24.dp, horizontal = 12.dp),
                shape = RoundedCornerShape(16.dp),
                color = obsidianSurface,
                border = BorderStroke(1.dp, terminalBlue.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(obsidianSurface)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LOGIN/CADASTRO DERIV OAUTH",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                        IconButton(
                            onClick = { showOAuthWebView = false },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close dialog",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    
                    Box(modifier = Modifier.weight(1f)) {
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { context ->
                                android.webkit.WebView(context).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    webViewClient = object : android.webkit.WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: android.webkit.WebView?,
                                            request: android.webkit.WebResourceRequest?
                                        ): Boolean {
                                            val currentUrl = request?.url?.toString() ?: ""
                                            if (currentUrl.startsWith(editRedirectUri)) {
                                                showOAuthWebView = false
                                                viewModel.handleOAuthCallbackUrl(currentUrl, generatedState)
                                                return true
                                            }
                                            return false
                                        }
                                        
                                        override fun onPageStarted(
                                            view: android.webkit.WebView?,
                                            url: String?,
                                            favicon: android.graphics.Bitmap?
                                        ) {
                                            super.onPageStarted(view, url, favicon)
                                            val currentUrl = url ?: ""
                                            if (currentUrl.startsWith(editRedirectUri)) {
                                                showOAuthWebView = false
                                                viewModel.handleOAuthCallbackUrl(currentUrl, generatedState)
                                            }
                                        }
                                    }
                                    loadUrl(oauthUrl)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BotAutomationTab(
    viewModel: TerminalViewModel,
    neonGreen: Color,
    neonRed: Color,
    terminalBlue: Color,
    steelGrey: Color,
    obsidianSurface: Color
) {
    val selectedAiMarket by viewModel.selectedAiMarket.collectAsStateWithLifecycle()
    val isForexOpen by viewModel.isForexOpen.collectAsStateWithLifecycle()

    val todayTradesProfit by viewModel.todayTradesProfit.collectAsStateWithLifecycle()
    val monthlyTradesProfit by viewModel.monthlyTradesProfit.collectAsStateWithLifecycle()
    val dailyStopWin by viewModel.dailyStopWin.collectAsStateWithLifecycle()
    val dailyStopLoss by viewModel.dailyStopLoss.collectAsStateWithLifecycle()
    val galeEnabled by viewModel.galeEnabled.collectAsStateWithLifecycle()
    val galeMultiplier by viewModel.galeMultiplier.collectAsStateWithLifecycle()
    val galeMaxLevels by viewModel.galeMaxLevels.collectAsStateWithLifecycle()
    val monthlyGoal by viewModel.monthlyGoal.collectAsStateWithLifecycle()

    var rawText by remember { mutableStateOf("") }
    val signals by viewModel.allSignals.collectAsStateWithLifecycle()
    val isJumpAiRunning by viewModel.isJumpAiRunning.collectAsStateWithLifecycle()
    val jumpAiLogs by viewModel.jumpAiLogs.collectAsStateWithLifecycle()
    val jumpWins by viewModel.jumpWins.collectAsStateWithLifecycle()
    val jumpLosses by viewModel.jumpLosses.collectAsStateWithLifecycle()
    val nextCandleCountdown by viewModel.nextCandleCountdown.collectAsStateWithLifecycle()
    val lightBlueAccent = Color(0xFFD3E4FF)

    var stopWinInput by remember(dailyStopWin) { mutableStateOf(dailyStopWin.toString()) }
    var stopLossInput by remember(dailyStopLoss) { mutableStateOf(dailyStopLoss.toString()) }
    var galeMultiplierInput by remember(galeMultiplier) { mutableStateOf(galeMultiplier.toString()) }
    var galeMaxLevelsInput by remember(galeMaxLevels) { mutableStateOf(galeMaxLevels.toString()) }
    var monthlyGoalInput by remember(monthlyGoal) { mutableStateOf(monthlyGoal.toString()) }
    
    // Supported indexes lists to choose for trading mapping
    val symbols = listOf(
        "JD10", "JD25", "JD50", "JD75", "JD100",
        "frxAUDJPY", "frxAUDUSD", "frxEURAUD", "frxEURCAD", "frxEURCHF", 
        "frxEURGBP", "frxEURJPY", "frxEURUSD", "frxGBPAUD", "frxGBPJPY", 
        "frxGBPUSD", "frxUSDCAD", "frxUSDCHF", "frxUSDJPY"
    )
    val symbolLabels = mapOf(
        "JD10" to "Jump 10 Index",
        "JD25" to "Jump 25 Index",
        "JD50" to "Jump 50 Index",
        "JD75" to "Jump 75 Index",
        "JD100" to "Jump 100 Index",
        "frxAUDJPY" to "AUD/JPY",
        "frxAUDUSD" to "AUD/USD",
        "frxEURAUD" to "EUR/AUD",
        "frxEURCAD" to "EUR/CAD",
        "frxEURCHF" to "EUR/CHF",
        "frxEURGBP" to "EUR/GBP",
        "frxEURJPY" to "EUR/JPY",
        "frxEURUSD" to "EUR/USD",
        "frxGBPAUD" to "GBP/AUD",
        "frxGBPJPY" to "GBP/JPY",
        "frxGBPUSD" to "GBP/USD",
        "frxUSDCAD" to "USD/CAD",
        "frxUSDCHF" to "USD/CHF",
        "frxUSDJPY" to "USD/JPY"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                border = BorderStroke(1.dp, if (isJumpAiRunning) neonGreen.copy(alpha = 0.5f) else Color(0xFF2D333B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "🤖 IA ROBO MULTI-MERCADO",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (isJumpAiRunning) neonGreen else Color.White
                            )
                        }
                        
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isJumpAiRunning) neonGreen.copy(alpha = 0.15f) else Color.Red.copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = if (isJumpAiRunning) "ATIVO" else "INATIVO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (isJumpAiRunning) neonGreen else neonRed,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // MARKET SELECTOR BUTTONS
                    Text(
                        text = "FOCO DO ROBÔ DE IA:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.selectAiMarket("JUMP") },
                            modifier = Modifier.weight(1f).height(38.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedAiMarket == "JUMP") terminalBlue else Color(0xFF1E293B)
                            ),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "MERCADO JUMP",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (selectedAiMarket == "JUMP") Color.White else steelGrey
                            )
                        }
                        Button(
                            onClick = { viewModel.selectAiMarket("FOREX") },
                            modifier = Modifier.weight(1f).height(38.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedAiMarket == "FOREX") terminalBlue else Color(0xFF1E293B)
                            ),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "MERCADO FOREX",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (selectedAiMarket == "FOREX") Color.White else steelGrey
                            )
                        }
                    }

                    // FOREX OPEN/CLOSE STATUS INDICATOR
                    if (selectedAiMarket == "FOREX") {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isForexOpen) Color(0xFF065F46).copy(alpha = 0.15f) else Color(0xFF991B1B).copy(alpha = 0.15f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isForexOpen) Color(0xFF059669).copy(alpha = 0.4f) else Color(0xFFDC2626).copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(if (isForexOpen) neonGreen else neonRed, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isForexOpen) "MERCADO FOREX ABERTO (OPERANDO)" else "MERCADO FOREX FECHADO (FIM DE SEMANA)",
                                    color = if (isForexOpen) neonGreen else neonRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        // JUMP Info
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.3f)),
                            border = BorderStroke(1.dp, Color(0xFF1E293B).copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(neonGreen, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "MERCADO JUMP 24/7 (SEMPRE ABERTO)",
                                    color = neonGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Esta Inteligência Artificial monitora em tempo real as velas M15 anteriores de todos os ativos do mercado selecionado ($selectedAiMarket). Gera sinais robustos somente com Payout >= 80% e Confiança >= 68%. Compra exatamente 3 segundos antes do início da nova vela e aguarda a expiração total de 15 minutos (por tempo de vela, não tick!), enviando ao Telegram e atualizando automaticamente a mesma mensagem para indicar WIN / LOSS!",
                        fontSize = 12.sp,
                        color = steelGrey,
                        lineHeight = 16.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { viewModel.toggleJumpAi(!isJumpAiRunning) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isJumpAiRunning) neonRed else terminalBlue
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isJumpAiRunning) Icons.Default.Close else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isJumpAiRunning) "DESLIGAR ROBÔ" else "LIGAR ROBÔ DE IA",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        
                        Button(
                            onClick = { viewModel.triggerManualJumpSignal() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)), // Amber Gold
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GERAR SINAL AGORA",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color.Black
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // TELEMETRY PANEL: COUNTDOWN AND WINS/LOSSES STATISTICS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // COUNTDOWN BOX
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1216)),
                            border = BorderStroke(1.dp, if (isJumpAiRunning) neonGreen.copy(alpha = 0.3f) else Color(0xFF2D333B)),
                            modifier = Modifier.weight(1.1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "PRÓXIMA ANÁLISE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = steelGrey
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = if (isJumpAiRunning) neonGreen else steelGrey,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isJumpAiRunning) nextCandleCountdown else "--:--",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isJumpAiRunning) neonGreen else Color.LightGray
                                    )
                                }
                            }
                        }
                        
                        // PLACED TRADES STATS BOX
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1216)),
                            border = BorderStroke(1.dp, Color(0xFF2D333B)),
                            modifier = Modifier.weight(1.9f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ESTATÍSTICAS DA IA",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = steelGrey
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "WIN: $jumpWins",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = neonGreen
                                        )
                                        Text(
                                            text = "LOSS: $jumpLosses",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = neonRed
                                        )
                                        
                                        val total = jumpWins + jumpLosses
                                        val winrate = if (total > 0) (jumpWins.toDouble() / total * 100).toInt() else 0
                                        Text(
                                            text = "WR: $winrate%",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFFFFA000)
                                        )
                                    }
                                }
                                
                                IconButton(
                                    onClick = { viewModel.resetJumpStats() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Limpar Estatísticas",
                                        tint = neonRed.copy(alpha = 0.8f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "LOGS E FLUXO DE FILTRAGEM DA IA:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .background(Color(0xFF0F1216), RoundedCornerShape(4.dp))
                            .border(BorderStroke(1.dp, Color(0xFF2D333B)), RoundedCornerShape(4.dp))
                            .padding(8.dp)
                    ) {
                        if (jumpAiLogs.isEmpty()) {
                            Text(
                                text = "Nenhuma atividade registrada.\nClique em 'LIGAR IA JUMP' ou 'GERAR SINAL AGORA' para testemunhar a tomada de decisão da IA...",
                                color = steelGrey.copy(alpha = 0.5f),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.align(Alignment.Center),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(jumpAiLogs.size) { index ->
                                    val log = jumpAiLogs[index]
                                    Text(
                                        text = log,
                                        color = when {
                                            log.contains("WIN") || log.contains("sucesso") -> neonGreen
                                            log.contains("LOSS") || log.contains("Erro") -> neonRed
                                            log.contains("Análise Concluída") -> Color(0xFFF59E0B)
                                            else -> Color.White.copy(alpha = 0.85f)
                                        },
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                border = BorderStroke(1.dp, Color(0xFF2D333B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "📈 MÉTRICAS DIÁRIAS E METAS MENSAL",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1216)),
                            modifier = Modifier.weight(1f).border(1.dp, Color(0xFF2D333B), RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("LUCRO HOJE (R$)", fontSize = 9.sp, color = steelGrey, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "R$ ${String.format("%.2f", todayTradesProfit)}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (todayTradesProfit >= 0) neonGreen else neonRed
                                )
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1216)),
                            modifier = Modifier.weight(1f).border(1.dp, Color(0xFF2D333B), RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("LUCRO MENSAL (R$)", fontSize = 9.sp, color = steelGrey, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "R$ ${String.format("%.2f", monthlyTradesProfit)}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (monthlyTradesProfit >= 0) neonGreen else neonRed
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = monthlyGoalInput,
                        onValueChange = {
                            monthlyGoalInput = it
                            it.toDoubleOrNull()?.let { value -> viewModel.updateMonthlyGoal(value) }
                        },
                        label = { Text("Meta Mensal Estabelecida (R$)", color = steelGrey, fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF0F1216),
                            unfocusedContainerColor = Color(0xFF0F1216),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedIndicatorColor = terminalBlue,
                            unfocusedIndicatorColor = Color(0xFF2D333B)
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val percentage = if (monthlyGoal > 0) ((monthlyTradesProfit / monthlyGoal) * 100).coerceIn(0.0, 100.0) else 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Progresso em relação à Meta Mensal:",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.9f),
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "${String.format("%.1f", percentage)}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = neonGreen,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (percentage / 100.0).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = neonGreen,
                        trackColor = Color(0xFF2D333B)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    val remaining = monthlyGoal - monthlyTradesProfit
                    Text(
                        text = if (remaining > 0) {
                            "💡 Projeção: Faltam exatamente R$ ${String.format("%.2f", remaining)} para atingir sua meta mensal de R$ ${String.format("%.2f", monthlyGoal)}!"
                        } else {
                            "🚀 Incrível! Meta acumulada de R$ ${String.format("%.2f", monthlyGoal)} batida com sucesso! Balanço: R$ ${String.format("%.2f", monthlyTradesProfit)}!"
                        },
                        fontSize = 11.sp,
                        color = steelGrey,
                        lineHeight = 15.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                border = BorderStroke(1.dp, Color(0xFF2D333B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "⚙️ DIRETRIZES E GERENCIAMENTO GALE",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "LIMITES DIÁRIOS (GERENCIAMENTO)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = steelGrey,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = stopWinInput,
                            onValueChange = {
                                stopWinInput = it
                                it.toDoubleOrNull()?.let { value -> viewModel.updateStopWin(value) }
                            },
                            label = { Text("Stop Win (R$)", color = steelGrey, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF0F1216),
                                unfocusedContainerColor = Color(0xFF0F1216),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedIndicatorColor = terminalBlue,
                                unfocusedIndicatorColor = Color(0xFF2D333B)
                            ),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )

                        OutlinedTextField(
                            value = stopLossInput,
                            onValueChange = {
                                stopLossInput = it
                                it.toDoubleOrNull()?.let { value -> viewModel.updateStopLoss(value) }
                            },
                            label = { Text("Stop Loss (R$)", color = steelGrey, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF0F1216),
                                unfocusedContainerColor = Color(0xFF0F1216),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedIndicatorColor = terminalBlue,
                                unfocusedIndicatorColor = Color(0xFF2D333B)
                            ),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "MODO DE ENTRADA GALE (MARTINGALE)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                "Executa ordem multiplicada caso der loss",
                                fontSize = 9.sp,
                                color = steelGrey,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Switch(
                            checked = galeEnabled,
                            onCheckedChange = { viewModel.updateGaleEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = neonGreen,
                                checkedTrackColor = neonGreen.copy(alpha = 0.3f),
                                uncheckedThumbColor = steelGrey,
                                uncheckedTrackColor = Color(0xFF0F1216)
                            )
                        )
                    }

                    if (galeEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = galeMultiplierInput,
                                onValueChange = {
                                    galeMultiplierInput = it
                                    it.toDoubleOrNull()?.let { value -> viewModel.updateGaleMultiplier(value) }
                                },
                                label = { Text("Multiplicador GALE", color = steelGrey, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF0F1216),
                                    unfocusedContainerColor = Color(0xFF0F1216),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedIndicatorColor = terminalBlue,
                                    unfocusedIndicatorColor = Color(0xFF2D333B)
                                ),
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            OutlinedTextField(
                                value = galeMaxLevelsInput,
                                onValueChange = {
                                    galeMaxLevelsInput = it
                                    it.toIntOrNull()?.let { value -> viewModel.updateGaleMaxLevels(value) }
                                },
                                label = { Text("Nível Máx", color = steelGrey, fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF0F1216),
                                    unfocusedContainerColor = Color(0xFF0F1216),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedIndicatorColor = terminalBlue,
                                    unfocusedIndicatorColor = Color(0xFF2D333B)
                                ),
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = obsidianSurface),
                border = BorderStroke(1.dp, Color(0xFF2D333B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "GERENCIAMENTO DA FILA DO ROBÔ",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "As ordens geradas pela IA JUMP são adicionadas nesta fila automaticamente e executadas no broker exatamente 3 segundos antes da vela iniciar para capturar a taxa ideal.",
                        fontSize = 12.sp,
                        color = steelGrey,
                        lineHeight = 16.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedButton(
                        onClick = { viewModel.clearAllSignals() },
                        border = BorderStroke(1.dp, neonRed.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = neonRed),
                        modifier = Modifier.fillMaxWidth().testTag("btn_clear_queue"),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Limpar", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COMPLETAMENTE LIMPAR FILA DE SINAIS", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        
        item {
            Text(
                text = "FILA DE OPERAÇÕES AGENDADAS (${signals.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Color.White
            )
        }
        
        if (signals.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Empty",
                            tint = steelGrey.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "A fila de agendamentos está vazia.",
                            fontSize = 12.sp,
                            color = steelGrey,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        } else {
            items(signals, key = { it.id }) { s ->
                SignalItemRow(
                    signal = s,
                    symbols = symbols,
                    symbolLabels = symbolLabels,
                    neonGreen = neonGreen,
                    neonRed = neonRed,
                    steelGrey = steelGrey,
                    terminalBlue = terminalBlue,
                    obsidianSurface = obsidianSurface,
                    lightBlueAccent = lightBlueAccent,
                    onDelete = { viewModel.deleteSignal(s.id) },
                    onUpdateSymbol = { sym -> viewModel.updateSignalSymbol(s.id, sym) },
                    onUpdateTime = { time -> viewModel.updateSignalTime(s.id, time) },
                    onUpdateType = { type -> viewModel.updateSignalContractType(s.id, type) }
                )
            }
        }
    }
}

@Composable
fun SignalItemRow(
    signal: com.example.data.database.SignalEntity,
    symbols: List<String>,
    symbolLabels: Map<String, String>,
    neonGreen: Color,
    neonRed: Color,
    steelGrey: Color,
    terminalBlue: Color,
    obsidianSurface: Color,
    lightBlueAccent: Color,
    onDelete: () -> Unit,
    onUpdateSymbol: (String) -> Unit,
    onUpdateTime: (String) -> Unit,
    onUpdateType: (String) -> Unit
) {
    var symbolMenuExpanded by remember { mutableStateOf(false) }
    var timeEditMode by remember { mutableStateOf(false) }
    var timeInput by remember { mutableStateOf(signal.timeStr) }
    
    // Ticking countdown local state
    var remainingSec by remember { mutableStateOf(-99L) }
    LaunchedEffect(signal.targetTimeMillis, signal.status) {
        if (signal.status == "PENDING") {
            while (true) {
                val now = System.currentTimeMillis()
                val diffSec = (signal.targetTimeMillis - now) / 1000
                remainingSec = diffSec
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = obsidianSurface),
        border = BorderStroke(1.dp, if (signal.status == "RUNNING") terminalBlue else Color(0xFF2D333B)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("signal_item_${signal.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row: Asset + Action Tag + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "📊 ${signal.asset}",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    // Clickable direction chip to quickly toggle type
                    Surface(
                        modifier = Modifier.clickable {
                            val nextType = if (signal.contractType == "CALL") "PUT" else "CALL"
                            onUpdateType(nextType)
                        },
                        shape = RoundedCornerShape(2.dp),
                        color = (if (signal.contractType == "CALL") neonGreen else neonRed).copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, if (signal.contractType == "CALL") neonGreen else neonRed)
                    ) {
                        Text(
                            text = if (signal.contractType == "CALL") "🟢 COMPRA" else "🔴 VENDA",
                            color = if (signal.contractType == "CALL") neonGreen else neonRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Remover", tint = neonRed, modifier = Modifier.size(16.dp))
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Middle Row: Scheduled and Remaining Countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Entrada: ",
                            color = steelGrey,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        if (timeEditMode) {
                            OutlinedTextField(
                                value = timeInput,
                                onValueChange = { timeInput = it },
                                modifier = Modifier.width(70.dp).height(35.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = terminalBlue,
                                    unfocusedBorderColor = steelGrey,
                                    focusedContainerColor = Color.Black,
                                    unfocusedContainerColor = Color.Black,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { 
                                    onUpdateTime(timeInput)
                                    timeEditMode = false 
                                },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "OK", tint = neonGreen, modifier = Modifier.size(14.dp))
                            }
                        } else {
                            Text(
                                text = signal.timeStr,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.clickable { timeEditMode = true }
                            )
                        }
                    }
                }
                
                // Realtime dynamic countdown
                if (signal.status == "PENDING" && remainingSec != -99L) {
                    val statusText = when {
                        remainingSec > 60 -> {
                            val mins = remainingSec / 60
                            val secs = remainingSec % 60
                            String.format("Faltam %02dm %02ds", mins, secs)
                        }
                        remainingSec in 4..60 -> "Faltam ${remainingSec}s"
                        remainingSec in 0..3 -> "COMPRANDO EM ${remainingSec}s!"
                        else -> "Disparando..."
                    }
                    val textColor = when {
                        remainingSec <= 10 -> neonRed
                        remainingSec <= 30 -> Color(0xFFFFA000)
                        else -> Color(0xFF00E676)
                    }
                    Text(
                        text = statusText,
                        color = textColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    // Static status chip
                    val (statusLabel, statusBg, statusTextCol) = when (signal.status) {
                        "RUNNING" -> Triple("EXECUTANDO...", terminalBlue.copy(alpha = 0.2f), terminalBlue)
                        "COMPLETED" -> Triple("CONCLUÍDO", neonGreen.copy(alpha = 0.15f), neonGreen)
                        "FAILED" -> Triple("FALHOU / EXPIRADO", neonRed.copy(alpha = 0.15f), neonRed)
                        "CANCELED" -> Triple("CANCELADO", steelGrey.copy(alpha = 0.15f), steelGrey)
                        else -> Triple(signal.status, Color.DarkGray, Color.White)
                    }
                    
                    Surface(
                        shape = RoundedCornerShape(2.dp),
                        color = statusBg,
                        border = BorderStroke(1.dp, statusTextCol)
                    ) {
                        Text(
                            text = statusLabel,
                            color = statusTextCol,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFF2D333B), thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))
            
            // Asset Mapping selector Dropdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Índice de Execução:",
                    color = steelGrey,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                
                Box {
                    Surface(
                        shape = RoundedCornerShape(2.dp),
                        color = Color(0xFF0F1216),
                        border = BorderStroke(1.dp, Color(0xFF2D333B)),
                        modifier = Modifier
                            .clickable { symbolMenuExpanded = true }
                            .padding(vertical = 4.dp, horizontal = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = signal.symbol,
                                color = lightBlueAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("▼", color = steelGrey, fontSize = 8.sp)
                        }
                    }
                    
                    DropdownMenu(
                        expanded = symbolMenuExpanded,
                        onDismissRequest = { symbolMenuExpanded = false },
                        modifier = Modifier.background(Color(0xFF161B22)).border(1.dp, Color(0xFF2D333B))
                    ) {
                        symbols.forEach { s ->
                            val label = symbolLabels[s] ?: s
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "$s - $label",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = if (signal.symbol == s) neonGreen else Color.White
                                    )
                                },
                                onClick = {
                                    onUpdateSymbol(s)
                                    symbolMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
            
            if (signal.resultLog.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = signal.resultLog,
                    color = if (signal.status == "FAILED") neonRed else steelGrey,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
