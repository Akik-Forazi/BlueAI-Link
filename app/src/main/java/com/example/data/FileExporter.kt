package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileExporter {

    fun formatChatLog(sessionTitle: String, messages: List<ChatMessageEntity>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val timestamp = sdf.format(Date())
        
        val builder = StringBuilder()
        builder.append("==================================================\n")
        builder.append("               AI BRIDGE USAGE LOGS               \n")
        builder.append("==================================================\n")
        builder.append("Session: $sessionTitle\n")
        builder.append("Exported At: $timestamp\n")
        builder.append("Total Messages: ${messages.size}\n")
        builder.append("==================================================\n\n")

        messages.forEach { msg ->
            val timeStr = sdf.format(Date(msg.timestamp))
            val senderLabel = msg.sender.uppercase(Locale.getDefault())
            builder.append("[$timeStr] $senderLabel:\n")
            builder.append("${msg.text}\n")
            builder.append("--------------------------------------------------\n\n")
        }

        builder.append("End of Log File\n")
        return builder.toString()
    }

    fun saveChatHistoryToDownloads(context: Context, fileName: String, textContent: String): Uri? {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AI_Bridge_Logs")
            }
            try {
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(textContent.toByteArray())
                    }
                    uri
                } else null
            } catch (e: Exception) {
                Log.e("FileExporter", "Error writing file via MediaStore: ", e)
                null
            }
        } else {
            try {
                val targetDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "AI_Bridge_Logs"
                )
                if (!targetDir.exists()) {
                    targetDir.mkdirs()
                }
                val targetFile = File(targetDir, fileName)
                FileOutputStream(targetFile).use { out ->
                    out.write(textContent.toByteArray())
                }
                Uri.fromFile(targetFile)
            } catch (e: Exception) {
                Log.e("FileExporter", "Error writing file directly: ", e)
                null
            }
        }
    }
}
