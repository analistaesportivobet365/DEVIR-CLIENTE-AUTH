package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "signals")
data class SignalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawText: String,
    val asset: String,
    val symbol: String,
    val contractType: String, // CALL or PUT
    val timeStr: String, // e.g., "14:15"
    val targetTimeMillis: Long,
    val status: String, // PENDING, RUNNING, COMPLETED, FAILED, CANCELED
    val resultLog: String = "",
    val telegramMsgId: Long? = null,
    val contractId: Long? = null
)
