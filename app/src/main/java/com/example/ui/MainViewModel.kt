package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.bluetooth.BluetoothConnectionState
import com.example.bluetooth.BluetoothService
import com.example.bluetooth.ScannedBluetoothDevice
import com.example.data.ChatMessageEntity
import com.example.data.ChatRepository
import com.example.data.ChatSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode

enum class ConnectionMode {
    BLUETOOTH,
    GEMINI_API,
    DEMO
}

class MainViewModel(
    private val repository: ChatRepository,
    private val bluetoothService: BluetoothService
) : ViewModel() {

    private val client = OkHttpClient()

    // Connection Mode
    private val _connectionMode = MutableStateFlow(ConnectionMode.DEMO)
    val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

    // Active session ID
    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    // All sessions
    val chatSessions: StateFlow<List<ChatSession>> = repository.allSessions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Current input text
    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    // Flag for loading/generating response
    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    // Bluetooth states from service
    val bluetoothState: StateFlow<BluetoothConnectionState> = bluetoothService.connectionState
    val scannedDevices: StateFlow<List<ScannedBluetoothDevice>> = bluetoothService.scannedDevices

    // Active session messages
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeSessionMessages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId != null) {
                repository.getMessagesForSession(sessionId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Active connection custom UUID input (as string)
    private val _customUuidString = MutableStateFlow("00001101-0000-1000-8000-00805F9B34FB")
    val customUuidString: StateFlow<String> = _customUuidString.asStateFlow()

    // Ollama model name for the laptop server setup guide and bridge setup
    private val _ollamaModelName = MutableStateFlow("llama3")
    val ollamaModelName: StateFlow<String> = _ollamaModelName.asStateFlow()

    // Tracking the last model message ID for real-time appending
    private var lastModelMessageId: Long? = null
    private var isWaitingForFirstChunk = false

    init {
        // Automatically create a default session if there are none
        viewModelScope.launch {
            chatSessions.collectLatest { sessions ->
                if (sessions.isEmpty()) {
                    createNewSession()
                } else if (_activeSessionId.value == null) {
                    _activeSessionId.value = sessions.first().id
                }
            }
        }

        // Listen for incoming Bluetooth messages and stream-append them
        viewModelScope.launch {
            bluetoothService.incomingMessages.collect { chunk ->
                handleIncomingBluetoothChunk(chunk)
            }
        }
    }

    fun setConnectionMode(mode: ConnectionMode) {
        _connectionMode.value = mode
        if (mode != ConnectionMode.BLUETOOTH) {
            bluetoothService.disconnect()
        }
    }

    fun setInputText(text: String) {
        _inputText.value = text
    }

    fun setCustomUuid(uuidStr: String) {
        _customUuidString.value = uuidStr
        try {
            bluetoothService.serviceUuid = UUID.fromString(uuidStr)
        } catch (e: Exception) {
            // Invalid UUID format, ignore update to service
        }
    }

    fun setOllamaModelName(name: String) {
        _ollamaModelName.value = name
    }

    // QR Code Scanning and Pairing Controls
    fun scanAndConnectQr(context: Context, onStatus: (String) -> Unit) {
        try {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()

            val scanner = GmsBarcodeScanning.getClient(context, options)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val rawValue = barcode.rawValue
                    if (rawValue != null) {
                        parseAndConnectQr(rawValue, onStatus)
                    } else {
                        onStatus("Error: QR Code was empty.")
                    }
                }
                .addOnFailureListener { e ->
                    onStatus("Scan failed: ${e.message}")
                }
        } catch (e: Exception) {
            onStatus("Scanner initialization failed: ${e.message}")
        }
    }

    private fun parseAndConnectQr(qrData: String, onStatus: (String) -> Unit) {
        try {
            val trimmed = qrData.trim()
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                val json = org.json.JSONObject(trimmed)
                val address = json.optString("address")
                val uuid = json.optString("uuid")
                val name = json.optString("name", "Laptop Server")

                if (!address.isNullOrEmpty()) {
                    if (!uuid.isNullOrEmpty()) {
                        setCustomUuid(uuid)
                    }
                    onStatus("Connecting to $name ($address)...")
                    connectToBluetoothDevice(address)
                } else {
                    onStatus("Error: No Bluetooth Address found in QR JSON.")
                }
            } else {
                if (trimmed.length == 17 && trimmed.contains(":")) {
                    onStatus("Connecting to Bluetooth address $trimmed...")
                    connectToBluetoothDevice(trimmed)
                } else {
                    onStatus("Scanned raw QR: $trimmed")
                }
            }
        } catch (e: Exception) {
            onStatus("QR Parsing failed: ${e.message}")
        }
    }

    // Bluetooth Controls
    fun startBluetoothScanning() {
        bluetoothService.startDiscovery()
    }

    fun stopBluetoothScanning() {
        bluetoothService.stopDiscovery()
    }

    fun connectToBluetoothDevice(address: String) {
        setConnectionMode(ConnectionMode.BLUETOOTH)
        bluetoothService.connectToDevice(address, viewModelScope)
    }

    fun disconnectBluetooth() {
        bluetoothService.disconnect()
    }

    fun isBluetoothSupported(): Boolean = bluetoothService.isBluetoothSupported()
    fun isBluetoothEnabled(): Boolean = bluetoothService.isBluetoothEnabled()
    fun hasBluetoothPermissions(): Boolean = bluetoothService.hasPermissions()
    fun getPairedDevices(): List<ScannedBluetoothDevice> = bluetoothService.getPairedDevices()

    // Chat Actions
    fun createNewSession() {
        viewModelScope.launch(Dispatchers.IO) {
            val session = ChatSession(title = "New Chat")
            val id = repository.insertSession(session)
            withContext(Dispatchers.Main) {
                _activeSessionId.value = id
            }
        }
    }

    fun selectSession(sessionId: Long) {
        _activeSessionId.value = sessionId
    }

    fun deleteSession(session: ChatSession) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSession(session)
            if (_activeSessionId.value == session.id) {
                withContext(Dispatchers.Main) {
                    _activeSessionId.value = chatSessions.value.firstOrNull { it.id != session.id }?.id
                }
            }
        }
    }

    fun sendMessage() {
        val text = _inputText.value.trim()
        if (text.isEmpty() || _isGenerating.value) return

        val sessionId = _activeSessionId.value ?: return

        _inputText.value = ""
        _isGenerating.value = true

        viewModelScope.launch(Dispatchers.IO) {
            // Update session title if it was default
            val currentSession = chatSessions.value.find { it.id == sessionId }
            if (currentSession != null && currentSession.title == "New Chat") {
                val newTitle = if (text.length > 25) text.take(25) + "..." else text
                repository.updateSessionTitle(sessionId, newTitle)
            }

            // Insert User Message
            val userMsg = ChatMessageEntity(
                sessionId = sessionId,
                sender = "user",
                text = text
            )
            insertMessageAndPrune(userMsg)

            // Direct actions based on current selected connection mode
            when (_connectionMode.value) {
                ConnectionMode.BLUETOOTH -> {
                    val isConnected = bluetoothState.value is BluetoothConnectionState.Connected
                    if (!isConnected) {
                        insertErrorMessage(sessionId, "Cannot send: Bluetooth is not connected to any server.")
                        _isGenerating.value = false
                        return@launch
                    }

                    isWaitingForFirstChunk = true
                    lastModelMessageId = null

                    val sent = bluetoothService.sendMessage(text)
                    if (!sent) {
                        insertErrorMessage(sessionId, "Failed to deliver message over Bluetooth socket.")
                        _isGenerating.value = false
                    }
                }
                ConnectionMode.GEMINI_API -> {
                    callGeminiApi(sessionId, text)
                }
                ConnectionMode.DEMO -> {
                    simulateDemoResponse(sessionId, text)
                }
            }
        }
    }

    private suspend fun insertErrorMessage(sessionId: Long, errorText: String) {
        insertMessageAndPrune(
            ChatMessageEntity(
                sessionId = sessionId,
                sender = "model",
                text = "⚠️ $errorText"
            )
        )
    }

    private fun handleIncomingBluetoothChunk(chunk: String) {
        val sessionId = _activeSessionId.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _isGenerating.value = true
            if (isWaitingForFirstChunk || lastModelMessageId == null) {
                // First chunk: Create a new model message
                val newMsg = ChatMessageEntity(
                    sessionId = sessionId,
                    sender = "model",
                    text = chunk
                )
                val id = insertMessageAndPrune(newMsg)
                lastModelMessageId = id
                isWaitingForFirstChunk = false
            } else {
                // Subsequent chunks: Append to existing message
                val messageId = lastModelMessageId ?: return@launch
                val currentMsg = repository.getMessageById(messageId)
                if (currentMsg != null) {
                    val updatedMsg = currentMsg.copy(text = currentMsg.text + chunk)
                    insertMessageAndPrune(updatedMsg)
                }
            }

            // Simple mechanism to consider generation completed when there are no new chunks
            // We can also have an end-of-response marker or just rely on manual complete or wait.
            // Let's reset isGenerating once the user manually triggers it, or keep it true until some quiet timeout.
            // For general fluid typing, we can let user send another message anytime.
            delay(1000)
            _isGenerating.value = false
        }
    }

    private fun callGeminiApi(sessionId: Long, prompt: String) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            viewModelScope.launch(Dispatchers.IO) {
                insertErrorMessage(
                    sessionId,
                    "Gemini API Key is not set! Please enter a valid API key in the AI Studio Secrets panel."
                )
                _isGenerating.value = false
            }
            return
        }

        // Prepare the JSON payload
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val mediaType = "application/json; charset=utf-8".toMediaType()

        val requestJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
        }

        val body = requestJson.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                viewModelScope.launch(Dispatchers.IO) {
                    insertErrorMessage(sessionId, "API Network failure: ${e.localizedMessage}")
                    _isGenerating.value = false
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val bodyString = resp.body?.string() ?: ""
                    viewModelScope.launch(Dispatchers.IO) {
                        if (!resp.isSuccessful) {
                            insertErrorMessage(sessionId, "Gemini API error (code ${resp.code}): $bodyString")
                            _isGenerating.value = false
                            return@launch
                        }

                        try {
                            val jsonObject = JSONObject(bodyString)
                            val candidates = jsonObject.getJSONArray("candidates")
                            val candidate = candidates.getJSONObject(0)
                            val content = candidate.getJSONObject("content")
                            val parts = content.getJSONArray("parts")
                            val textResponse = parts.getJSONObject(0).getString("text")

                            insertMessageAndPrune(
                                ChatMessageEntity(
                                    sessionId = sessionId,
                                    sender = "model",
                                    text = textResponse
                                )
                            )
                        } catch (e: Exception) {
                            insertErrorMessage(sessionId, "Failed to parse API response: ${e.localizedMessage}")
                        } finally {
                            _isGenerating.value = false
                        }
                    }
                }
            }
        })
    }

    private suspend fun simulateDemoResponse(sessionId: Long, prompt: String) {
        delay(1000) // simulate typing latency

        val responseText = when {
            prompt.contains("hello", ignoreCase = true) || prompt.contains("hi", ignoreCase = true) -> {
                "Hi! I'm BlueAI, your local companion. Once connected via Bluetooth, I can forward this conversation directly to your local AI model (like Ollama, Llama, or Mistral) running on your laptop. Try setting up the connection!"
            }
            prompt.contains("help", ignoreCase = true) || prompt.contains("guide", ignoreCase = true) -> {
                "To get started, switch to the **Setup Guide** tab. It contains the exact Python code and step-by-step setup to turn your laptop into a Bluetooth AI server!"
            }
            prompt.contains("ollama", ignoreCase = true) || prompt.contains("llama", ignoreCase = true) -> {
                "Ollama is perfect for local serving! You can easily bind its output to a virtual Bluetooth serial/COM port, or use our customized Bluetooth socket Python bridge."
            }
            else -> {
                "This is a simulated response in **Demo Mode**.\n\nYour message: \"$prompt\"\n\nTo talk to a real model:\n1. Enable **Bluetooth Mode** at the top.\n2. Open the **Devices panel** (tap the Bluetooth icon or scan button) and select your paired laptop.\n3. Run our server script on your laptop. (See the **Setup Guide** tab for details!)"
            }
        }

        insertMessageAndPrune(
            ChatMessageEntity(
                sessionId = sessionId,
                sender = "model",
                text = responseText
            )
        )
        _isGenerating.value = false
    }

    private suspend fun insertMessageAndPrune(message: ChatMessageEntity): Long {
        val id = repository.insertMessage(message)
        repository.pruneMessagesByTokenLimit(message.sessionId, 1000000)
        return id
    }

    fun exportSessionChatLogs(context: Context, callback: (String) -> Unit) {
        val sessionId = _activeSessionId.value ?: return
        val currentSession = chatSessions.value.find { it.id == sessionId }
        val sessionTitle = currentSession?.title ?: "Chat"
        val messages = activeSessionMessages.value
        
        viewModelScope.launch(Dispatchers.IO) {
            val formatted = com.example.data.FileExporter.formatChatLog(sessionTitle, messages)
            val fileName = "AI_Bridge_Log_${sessionTitle.replace(" ", "_")}_${System.currentTimeMillis()}.txt"
            val uri = com.example.data.FileExporter.saveChatHistoryToDownloads(context, fileName, formatted)
            withContext(Dispatchers.Main) {
                if (uri != null) {
                    callback("Successfully exported to: Downloads/AI_Bridge_Logs/$fileName")
                } else {
                    callback("Failed to export logs. Please check storage access.")
                }
            }
        }
    }

    fun autoExportHistory(context: Context) {
        val sessionId = _activeSessionId.value ?: return
        val currentSession = chatSessions.value.find { it.id == sessionId }
        val sessionTitle = currentSession?.title ?: "Chat"
        val messages = activeSessionMessages.value
        if (messages.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            val formatted = com.example.data.FileExporter.formatChatLog(sessionTitle, messages)
            val fileName = "AI_Bridge_Latest_History.txt"
            com.example.data.FileExporter.saveChatHistoryToDownloads(context, fileName, formatted)
        }
    }
}

class MainViewModelFactory(
    private val repository: ChatRepository,
    private val bluetoothService: BluetoothService
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository, bluetoothService) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
