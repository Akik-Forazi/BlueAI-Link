package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.bluetooth.BluetoothConnectionState
import com.example.bluetooth.BluetoothService
import com.example.bluetooth.ScannedBluetoothDevice
import com.example.data.AppDatabase
import com.example.data.ChatMessageEntity
import com.example.data.ChatRepository
import com.example.data.ChatSession
import com.example.ui.ConnectionMode
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.*

import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getDatabase(this)
        val repository = ChatRepository(database.chatDao())
        val bluetoothService = BluetoothService(this)

        val viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(repository, bluetoothService)
        )[MainViewModel::class.java]

        setContent {
            MyApplicationTheme {
                MainAppScreen(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var currentTab by remember { mutableStateOf(0) }

    // Collect variables from ViewModel
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val chatSessions by viewModel.chatSessions.collectAsStateWithLifecycle()
    val connectionMode by viewModel.connectionMode.collectAsStateWithLifecycle()
    val bluetoothState by viewModel.bluetoothState.collectAsStateWithLifecycle()

    var showSessionsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Dynamic Top Status subtitle and color
    val (statusText, statusColor) = when (connectionMode) {
        ConnectionMode.BLUETOOTH -> {
            when (val state = bluetoothState) {
                is BluetoothConnectionState.Connected -> "Connected: ${state.deviceName}" to Color(0xFF34A853)
                is BluetoothConnectionState.Connecting -> "Connecting..." to Color(0xFFF1C40F)
                is BluetoothConnectionState.Scanning -> "Scanning Devices..." to Color(0xFF005AC1)
                is BluetoothConnectionState.Disconnected -> "Bluetooth Disconnected" to Color(0xFF44474E)
                is BluetoothConnectionState.Error -> "BT Error: ${state.message}" to Color(0xFFEF5350)
            }
        }
        ConnectionMode.GEMINI_API -> "Cloud: Gemini Smart Mode" to Color(0xFF005AC1)
        ConnectionMode.DEMO -> "Offline Sandbox" to Color(0xFF44474E)

    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "BlueAI Link",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = statusText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 240.dp)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = HDPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            viewModel.exportSessionChatLogs(context) { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.testTag("export_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Export Chat Logs",
                            tint = HDPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { showSessionsDialog = true },
                        modifier = Modifier.testTag("sessions_history_button")
                    ) {
                        Box(modifier = Modifier.padding(4.dp)) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Chat Sessions"
                            )
                            if (chatSessions.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .background(Color(0xFFEF5350), CircleShape)
                                        .size(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        chatSessions.size.toString(),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.Message, contentDescription = "Chat") },
                    label = { Text("Chat", fontWeight = if (currentTab == 0) FontWeight.Bold else FontWeight.Normal, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = Color(0xFF64748B),
                        indicatorColor = MaterialTheme.colorScheme.tertiary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedTextColor = Color(0xFF64748B)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.Refresh, contentDescription = "Devices") },
                    label = { Text("Devices", fontWeight = if (currentTab == 1) FontWeight.Bold else FontWeight.Normal, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = Color(0xFF64748B),
                        indicatorColor = MaterialTheme.colorScheme.tertiary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedTextColor = Color(0xFF64748B)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.Code, contentDescription = "Setup Guide") },
                    label = { Text("Setup Guide", fontWeight = if (currentTab == 2) FontWeight.Bold else FontWeight.Normal, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = Color(0xFF64748B),
                        indicatorColor = MaterialTheme.colorScheme.tertiary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedTextColor = Color(0xFF64748B)
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (currentTab) {
                0 -> ChatTabScreen(viewModel = viewModel)
                1 -> DevicesTabScreen(viewModel = viewModel)
                2 -> SetupGuideTabScreen(viewModel = viewModel)
            }
        }
    }

    // Sessions dialog for viewing and deleting past sessions
    if (showSessionsDialog) {
        SessionsManagementDialog(
            sessions = chatSessions,
            activeSessionId = activeSessionId,
            onSessionSelect = {
                viewModel.selectSession(it)
                showSessionsDialog = false
                currentTab = 0
            },
            onSessionDelete = { viewModel.deleteSession(it) },
            onNewSession = {
                viewModel.createNewSession()
                showSessionsDialog = false
                currentTab = 0
            },
            onDismiss = { showSessionsDialog = false }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            viewModel = viewModel,
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
fun ConnectionModeSelector(
    selectedMode: ConnectionMode,
    onModeSelected: (ConnectionMode) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val activeIcon = when (selectedMode) {
        ConnectionMode.BLUETOOTH -> Icons.Default.Bolt
        ConnectionMode.GEMINI_API -> Icons.Default.Cloud
        ConnectionMode.DEMO -> Icons.Default.Smartphone
    }

    val activeLabel = when (selectedMode) {
        ConnectionMode.BLUETOOTH -> "Bluetooth"
        ConnectionMode.GEMINI_API -> "Gemini API"
        ConnectionMode.DEMO -> "Demo Mode"
    }

    Box {
        Button(
            onClick = { expanded = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = when (selectedMode) {
                    ConnectionMode.BLUETOOTH -> HDSecondaryContainer
                    ConnectionMode.GEMINI_API -> HDPrimaryContainer
                    ConnectionMode.DEMO -> HDSecondaryContainer
                },
                contentColor = when (selectedMode) {
                    ConnectionMode.BLUETOOTH -> HDPrimary
                    ConnectionMode.GEMINI_API -> HDPrimary
                    ConnectionMode.DEMO -> Color(0xFF44474E)
                }
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .height(38.dp)
                .testTag("mode_selector_button"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(activeIcon, contentDescription = activeLabel, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(activeLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
        ) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bolt, contentDescription = "BT", tint = HDPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bluetooth Mode", color = MaterialTheme.colorScheme.onSurface)
                    }
                },
                onClick = {
                    onModeSelected(ConnectionMode.BLUETOOTH)
                    expanded = false
                }
            )
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Cloud, contentDescription = "Gemini", tint = HDPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gemini API Mode", color = MaterialTheme.colorScheme.onSurface)
                    }
                },
                onClick = {
                    onModeSelected(ConnectionMode.GEMINI_API)
                    expanded = false
                }
            )
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Smartphone, contentDescription = "Demo", tint = Color(0xFF44474E), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Demo Sandbox", color = MaterialTheme.colorScheme.onSurface)
                    }
                },
                onClick = {
                    onModeSelected(ConnectionMode.DEMO)
                    expanded = false
                }
            )
        }
    }
}

@Composable
fun ChatTabScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val messages by viewModel.activeSessionMessages.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // Automatically scroll to the bottom when new messages arrive
    LaunchedEffect(messages.size, isGenerating) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Automatically export usage logs when messages change
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            viewModel.autoExportHistory(context)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                EmptyChatView(
                    onSendQuickPrompt = { prompt ->
                        viewModel.setInputText(prompt)
                        viewModel.sendMessage()
                    }
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(modifier = Modifier.height(8.dp)) }

                items(messages) { message ->
                    ChatMessageBubble(message = message)
                }

                if (isGenerating) {
                    item {
                        StreamTypingIndicator()
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }

        // Input Area
        ChatInputBar(
            inputText = inputText,
            isGenerating = isGenerating,
            onTextChange = { viewModel.setInputText(it) },
            onSend = { viewModel.sendMessage() }
        )
    }
}

@Composable
fun EmptyChatView(onSendQuickPrompt: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary)
                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = "Ready",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Connect & Converse",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Ready to talk with your laptop's local model. Run Ollama or your LLM server and connect via Bluetooth.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF44474E),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = "Quick Prompts",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF44474E),
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(8.dp))
        val prompts = listOf(
            "Hello local AI, what models are you running?",
            "Explain deep learning vs traditional programming.",
            "Write a Python script to scan Bluetooth devices."
        )

        prompts.forEach { prompt ->
            Card(
                onClick = { onSendQuickPrompt(prompt) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Send Prompt",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = prompt,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ChatMessageBubble(message: ChatMessageEntity) {
    val isUser = message.sender == "user"
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bubbleBg = if (isUser) {
        Brush.horizontalGradient(listOf(HDPrimary, HDPrimary))
    } else {
        Brush.horizontalGradient(listOf(HDTerminalBg, HDTerminalBg))
    }
    val contentColor = if (isUser) Color.White else HDTerminalText

    val shape = if (isUser) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 2.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
    }

    val formattedTime = remember(message.timestamp) {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        sdf.format(Date(message.timestamp))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_message_${message.id}"),
        horizontalAlignment = alignment
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(shape)
                .background(bubbleBg)
                .border(
                    width = if (isUser) 0.dp else 1.dp,
                    color = if (isUser) Color.Transparent else HDOutline,
                    shape = shape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column {
                Text(
                    text = message.text,
                    color = contentColor,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = if (isUser) FontFamily.Default else FontFamily.Monospace,
                    fontSize = if (isUser) 15.sp else 13.sp,
                    lineHeight = if (isUser) 20.sp else 18.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formattedTime,
                    fontSize = 10.sp,
                    color = if (isUser) Color(0xFFD3E4FF) else Color(0xFF888888),
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
fun StreamTypingIndicator() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp))
                .background(HDTerminalBg)
                .border(1.dp, HDOutline, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = HDTerminalGreen
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Streaming Local AI response...",
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    color = HDTerminalGreen
                )
            }
        }
    }
}

@Composable
fun ChatInputBar(
    inputText: String,
    isGenerating: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = inputText,
                onValueChange = onTextChange,
                placeholder = { Text("Command local model...", color = Color(0xFF44474E).copy(alpha = 0.6f)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                ),
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(
                    onSend = { onSend() }
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .border(1.dp, HDOutline, RoundedCornerShape(28.dp))
                    .testTag("prompt_input"),
                maxLines = 4
            )

            Spacer(modifier = Modifier.width(12.dp))

            IconButton(
                onClick = onSend,
                enabled = inputText.trim().isNotEmpty() && !isGenerating,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (inputText.trim().isNotEmpty() && !isGenerating) {
                            HDPrimary
                        } else {
                            HDSecondaryContainer
                        }
                    )
                    .testTag("send_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Send",
                        tint = if (inputText.trim().isNotEmpty() && !isGenerating) Color.White else Color(0xFF44474E).copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DevicesTabScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scannedDevices by viewModel.scannedDevices.collectAsStateWithLifecycle()
    val bluetoothState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val customUuidString by viewModel.customUuidString.collectAsStateWithLifecycle()

    var hasPermissions by remember { mutableStateOf(viewModel.hasBluetoothPermissions()) }
    var isEnabled by remember { mutableStateOf(viewModel.isBluetoothEnabled()) }

    // Recheck permissions/enabled when coming to screen
    LaunchedEffect(Unit) {
        hasPermissions = viewModel.hasBluetoothPermissions()
        isEnabled = viewModel.isBluetoothEnabled()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = results.values.all { it }
        if (hasPermissions) {
            Toast.makeText(context, "Bluetooth permissions granted!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Permissions required to scan Bluetooth devices.", Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Core BT Status panel
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, HDOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bluetooth System Status",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isEnabled) Color(0xFF34A853) else Color(0xFFEF5350)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isEnabled) "ENABLED" else "DISABLED",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (!viewModel.isBluetoothSupported()) {
                        Text(
                            text = "⚠️ Bluetooth is not supported on this device.",
                            color = Color(0xFFEF5350),
                            fontSize = 13.sp
                        )
                    } else if (!hasPermissions) {
                        Column {
                            Text(
                                text = "Bluetooth scanner permissions are missing. We need these to connect with your laptop.",
                                fontSize = 13.sp,
                                color = Color(0xFF44474E)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        arrayOf(
                                            Manifest.permission.BLUETOOTH_SCAN,
                                            Manifest.permission.BLUETOOTH_CONNECT
                                        )
                                    } else {
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    }
                                    permissionLauncher.launch(permissions)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = HDPrimary)
                            ) {
                                Text("Grant BT Permissions")
                            }
                        }
                    } else {
                        Text(
                            text = "Permissions: Granted. You can safely scan for and connect with your PC/laptop.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF34A853)
                        )
                    }
                }
            }
        }

        // Scanning actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bluetooth Devices",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row {
                    if (bluetoothState is BluetoothConnectionState.Connected) {
                        Button(
                            onClick = { viewModel.disconnectBluetooth() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                        ) {
                            Text("Disconnect", color = Color.White)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Button(
                        onClick = {
                            if (hasPermissions) {
                                if (bluetoothState is BluetoothConnectionState.Scanning) {
                                    viewModel.stopBluetoothScanning()
                                } else {
                                    viewModel.startBluetoothScanning()
                                }
                            } else {
                                    Toast.makeText(context, "Permissions are required to scan.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (bluetoothState is BluetoothConnectionState.Scanning) HDSecondaryContainer else HDPrimary
                        ),
                        modifier = Modifier.testTag("scan_button")
                    ) {
                        if (bluetoothState is BluetoothConnectionState.Scanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = HDPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stop", color = HDPrimary)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Scan", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan")
                        }
                    }
                }
            }
        }

        // Active Connection Info if connected
        if (bluetoothState is BluetoothConnectionState.Connected) {
            val state = bluetoothState as BluetoothConnectionState.Connected
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, HDOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE8F5E9)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Connected", tint = Color(0xFF34A853))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Active Link Established",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${state.deviceName} (${state.deviceAddress})",
                                color = Color(0xFF34A853),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Saved paired devices
        val paired = viewModel.getPairedDevices()
        if (paired.isNotEmpty()) {
            item {
                Text(
                    text = "My Paired Devices (Recommended)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF64748B)
                )
            }

            items(paired) { device ->
                DeviceListItem(
                    device = device,
                    isConnecting = bluetoothState is BluetoothConnectionState.Connecting,
                    onConnect = { viewModel.connectToBluetoothDevice(device.address) }
                )
            }
        }

        // Nearby Scanned Devices
        val nearby = scannedDevices.filter { !it.isPaired }
        item {
            Text(
                text = "Discovered Nearby Devices (${nearby.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF64748B)
            )
        }

        if (nearby.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (bluetoothState is BluetoothConnectionState.Scanning) "Searching for local servers..." else "No scanned devices. Tap scan above to search.",
                            fontSize = 13.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(nearby) { device ->
                DeviceListItem(
                    device = device,
                    isConnecting = bluetoothState is BluetoothConnectionState.Connecting,
                    onConnect = { viewModel.connectToBluetoothDevice(device.address) }
                )
            }
        }
    }
}

@Composable
fun DeviceListItem(
    device: ScannedBluetoothDevice,
    isConnecting: Boolean,
    onConnect: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, HDOutline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_item_${device.address}"),
        onClick = { if (!isConnecting) onConnect() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (device.isPaired) Icons.Default.Smartphone else Icons.Default.Refresh,
                        contentDescription = "Device Type",
                        tint = HDPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = device.name ?: "Unnamed Device",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = device.address,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF44474E)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(HDSecondaryContainer)
                    .border(1.dp, HDOutline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (device.isPaired) "Connect Saved" else "Pair & Connect",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = HDPrimary
                )
            }
        }
    }
}

@Composable
fun SetupGuideTabScreen(viewModel: MainViewModel) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var isScriptCopied by remember { mutableStateOf(false) }
    val ollamaModel by viewModel.ollamaModelName.collectAsStateWithLifecycle()

    val pythonScript = """
import socket
import json
import urllib.request

# Configuration
PORT = 1      # Standard RFCOMM port
UUID = "00001101-0000-1000-8000-00805F9B34FB" # Matching SPP UUID
OLLAMA_URL = "http://localhost:11434/api/generate"
MODEL_NAME = "$ollamaModel" # Dynamic model configured in app settings

print("BlueAI Bluetooth Link Server Starting...")
print("Make sure your laptop's Bluetooth is turned on and discoverable.")

# Create an RFCOMM Bluetooth socket
server_sock = socket.socket(socket.AF_BLUETOOTH, socket.SOCK_STREAM, socket.BTPROTO_RFCOMM)
server_sock.bind(("", PORT))
server_sock.listen(1)

# Advertise service
try:
    import bluetooth
    bluetooth.advertise_service(server_sock, "BlueAI Local AI Server",
                                service_id=UUID,
                                service_classes=[UUID, bluetooth.SERIAL_PORT_CLASS],
                                profiles=[bluetooth.SERIAL_PORT_PROFILE])
    print("Service advertised successfully!")
except ImportError:
    print("PyBluez not installed. Connection might still work if Bluetooth SPP is configured on your OS.")

try:
    while True:
        print("\nWaiting for Bluetooth connection from Android device...")
        client_sock, client_info = server_sock.accept()
        print(f"Accepted connection from {client_info}")

        buffer = ""
        while True:
            try:
                data = client_sock.recv(1024)
                if not data:
                    break
                buffer += data.decode("utf-8")
                
                if "\n" in buffer:
                    line, buffer = buffer.split("\n", 1)
                    prompt = line.strip()
                    if not prompt:
                        continue
                        
                    print(f"User Prompt Received: '{prompt}'")
                    print(f"Calling local Ollama model '{MODEL_NAME}'...")
                    
                    payload = {
                        "model": MODEL_NAME,
                        "prompt": prompt,
                        "stream": True
                    }
                    
                    req = urllib.request.Request(
                        OLLAMA_URL,
                        data=json.dumps(payload).encode("utf-8"),
                        headers={"Content-Type": "application/json"}
                    )
                    
                    try:
                        with urllib.request.urlopen(req) as response:
                            print("Streaming response back: ", end="", flush=True)
                            for response_line in response:
                                if response_line:
                                    resp_json = json.loads(response_line.decode("utf-8"))
                                    chunk = resp_json.get("response", "")
                                    print(chunk, end="", flush=True)
                                    client_sock.send(chunk.encode("utf-8"))
                            print()
                    except Exception as ollama_err:
                        err_msg = f"Ollama Error: {str(ollama_err)}. Is Ollama running?"
                        print(err_msg)
                        client_sock.send(err_msg.encode("utf-8"))
                        
            except IOError:
                break
            except Exception as err:
                print(f"Error: {err}")
                break
                
        client_sock.close()
        print("Bluetooth client disconnected.")

except KeyboardInterrupt:
    print("\nStopping BlueAI Server.")
finally:
    server_sock.close()
"""

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Laptop Server Setup Guide",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Turn your laptop into a local LLM Bluetooth backend in 3 easy steps.",
                fontSize = 13.sp,
                color = Color(0xFF44474E)
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, HDOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Step 1: Install Ollama",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = HDPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "1. Download Ollama from ollama.com and install it.\n2. In your terminal, download and run llama3 (or mistral, phi3) by typing:\n   ollama run llama3",
                        fontSize = 13.sp,
                        color = Color(0xFF44474E),
                        lineHeight = 20.sp
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, HDOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Step 2: Run Bluetooth Bridge",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = HDPrimary
                        )
                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(pythonScript))
                                isScriptCopied = true
                                Toast.makeText(context, "Script copied to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isScriptCopied) Color(0xFFE8F5E9) else HDSecondaryContainer
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(32.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isScriptCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy",
                                tint = if (isScriptCopied) Color(0xFF34A853) else HDPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isScriptCopied) "Copied" else "Copy Script",
                                fontSize = 11.sp,
                                color = if (isScriptCopied) Color(0xFF34A853) else HDPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "1. Copy our customized Python script above.\n2. Save it as `bluetooth_server.py` on your laptop.\n3. Make sure python is installed. (You may optionally install pybluez, but it works on standard socket as well).",
                        fontSize = 13.sp,
                        color = Color(0xFF44474E),
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(HDTerminalBg)
                            .border(1.dp, HDOutline, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        LazyColumn {
                            item {
                                Text(
                                    text = pythonScript,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = HDTerminalGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, HDOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Step 3: Pair & Launch",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = HDPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "1. In your laptop terminal, run:\n   python bluetooth_server.py\n2. Pair your phone with your laptop in Android Bluetooth settings.\n3. Open our **Devices tab**, select your laptop, and press Connect.\n4. Start chatting!",
                        fontSize = 13.sp,
                        color = Color(0xFF44474E),
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
fun BorderStroke(width: androidx.compose.ui.unit.Dp, color: Color) = remember(width, color) {
    androidx.compose.foundation.BorderStroke(width, color)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsManagementDialog(
    sessions: List<ChatSession>,
    activeSessionId: Long?,
    onSessionSelect: (Long) -> Unit,
    onSessionDelete: (ChatSession) -> Unit,
    onNewSession: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chat History",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White
                )
                IconButton(
                    onClick = onNewSession,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0284C7))
                        .testTag("create_new_session")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New Session", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 300.dp)) {
                if (sessions.isEmpty()) {
                    Text(
                        text = "No saved chat history.",
                        fontSize = 13.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sessions) { session ->
                            val isActive = session.id == activeSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActive) Color(0xFF1E293B) else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (isActive) Color(0xFF00E5FF) else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSessionSelect(session.id) }
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = Icons.Default.Message,
                                        contentDescription = "Session",
                                        tint = if (isActive) Color(0xFF00E5FF) else Color(0xFF64748B),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = session.title,
                                        fontSize = 13.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActive) Color.White else Color(0xFF94A3B8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onSessionDelete(session) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFEF5350),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B))
            ) {
                Text("Dismiss", color = Color.White)
            }
        },
        containerColor = Color(0xFF0F172A)
    )
}

@Composable
fun SettingsDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val connectionMode by viewModel.connectionMode.collectAsStateWithLifecycle()
    val customUuidString by viewModel.customUuidString.collectAsStateWithLifecycle()
    val ollamaModelName by viewModel.ollamaModelName.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Bridge & Engine Settings",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Connection Mode
                item {
                    Text(
                        text = "Connection Mode",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = HDPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Bluetooth Mode Card
                        ModeCard(
                            title = "Local Laptop Bluetooth Link",
                            description = "Connect to your laptop running the python bridge script. Runs a fully offline model.",
                            icon = Icons.Default.Bolt,
                            isSelected = connectionMode == ConnectionMode.BLUETOOTH,
                            onClick = { viewModel.setConnectionMode(ConnectionMode.BLUETOOTH) }
                        )

                        // Gemini Mode Card
                        ModeCard(
                            title = "Gemini Cloud API",
                            description = "Connect directly to Google Gemini APIs over WiFi. Rich features, requires API key.",
                            icon = Icons.Default.Cloud,
                            isSelected = connectionMode == ConnectionMode.GEMINI_API,
                            onClick = { viewModel.setConnectionMode(ConnectionMode.GEMINI_API) }
                        )

                        // Demo Mode Card
                        ModeCard(
                            title = "Offline Sandbox (Demo)",
                            description = "Local mock environment for testing and safe play without network or bluetooth.",
                            icon = Icons.Default.Smartphone,
                            isSelected = connectionMode == ConnectionMode.DEMO,
                            onClick = { viewModel.setConnectionMode(ConnectionMode.DEMO) }
                        )
                    }
                }

                // Section 2: Local Ollama Model Configuration
                item {
                    Text(
                        text = "Laptop LLM Model",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = HDPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    OutlinedTextField(
                        value = ollamaModelName,
                        onValueChange = { viewModel.setOllamaModelName(it) },
                        textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                        label = { Text("Ollama Model Name") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HDPrimary,
                            unfocusedBorderColor = HDOutline,
                            focusedLabelColor = HDPrimary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    // Quick Preset Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("llama3", "llama3.2", "mistral", "gemma").forEach { preset ->
                            val isSelected = ollamaModelName.trim().lowercase() == preset
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) HDPrimary else HDSecondaryContainer)
                                    .clickable { viewModel.setOllamaModelName(preset) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color(0xFF44474E)
                                )
                            }
                        }
                    }
                    Text(
                        text = "We will dynamically update the Setup Guide Python script with this model name.",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Section 3: Custom Bluetooth SPP UUID
                item {
                    Text(
                        text = "Bluetooth SPP Protocol (UUID)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = HDPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customUuidString,
                            onValueChange = { viewModel.setCustomUuid(it) },
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface),
                            label = { Text("UUID String") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = HDPrimary,
                                unfocusedBorderColor = HDOutline,
                                focusedLabelColor = HDPrimary,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        
                        Button(
                            onClick = { viewModel.setCustomUuid("00001101-0000-1000-8000-00805F9B34FB") },
                            colors = ButtonDefaults.buttonColors(containerColor = HDSecondaryContainer),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Reset", color = Color(0xFF44474E), fontSize = 11.sp)
                        }
                    }
                    Text(
                        text = "Default SPP is 00001101-0000-1000-8000-00805F9B34FB.",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Section 4: Scan Laptop Server QR Code
                item {
                    Text(
                        text = "Instant QR Pairing",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = HDPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Button(
                        onClick = {
                            viewModel.scanAndConnectQr(context) { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                if (msg.contains("Connecting")) {
                                    onDismiss() // Close settings when connecting succeeds
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HDPrimary),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Scan QR",
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan Laptop QR Code", color = Color.White)
                    }
                    Text(
                        text = "Scan the terminal QR code generated by running python server.py on your laptop to connect automatically.",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = HDPrimary)
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
fun ModeCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) HDPrimaryContainer else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) HDPrimary else HDOutline
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) HDPrimary else Color(0xFF44474E),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (isSelected) HDPrimary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    fontSize = 11.sp,
                    color = Color(0xFF44474E)
                )
            }
        }
    }
}
