package com.example.data

import kotlinx.coroutines.flow.Flow

class ChatRepository(private val chatDao: ChatDao) {
    val allSessions: Flow<List<ChatSession>> = chatDao.getAllSessions()

    fun getMessagesForSession(sessionId: Long): Flow<List<ChatMessageEntity>> {
        return chatDao.getMessagesForSession(sessionId)
    }

    suspend fun insertSession(session: ChatSession): Long {
        return chatDao.insertSession(session)
    }

    suspend fun insertMessage(message: ChatMessageEntity): Long {
        return chatDao.insertMessage(message)
    }

    suspend fun getMessageById(messageId: Long): ChatMessageEntity? {
        return chatDao.getMessageById(messageId)
    }

    suspend fun updateSession(session: ChatSession) {
        chatDao.updateSession(session)
    }

    suspend fun updateSessionTitle(sessionId: Long, title: String) {
        chatDao.updateSessionTitle(sessionId, title)
    }

    suspend fun deleteSession(session: ChatSession) {
        chatDao.deleteMessagesForSession(session.id)
        chatDao.deleteSession(session)
    }

    suspend fun pruneMessagesForSession(sessionId: Long, limit: Int) {
        chatDao.pruneMessagesForSession(sessionId, limit)
    }

    suspend fun pruneMessagesByTokenLimit(sessionId: Long, maxTokens: Int) {
        val messages = chatDao.getMessagesForSessionOrderedNewest(sessionId)
        var cumulativeTokens = 0
        for (msg in messages) {
            val estimatedMsgTokens = if (msg.text.isEmpty()) 0 else (msg.text.length / 4).coerceAtLeast(1)
            if (cumulativeTokens + estimatedMsgTokens > maxTokens) {
                chatDao.deleteMessageById(msg.id)
            } else {
                cumulativeTokens += estimatedMsgTokens
            }
        }
    }
}
