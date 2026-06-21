package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trades")
data class TradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contractId: Long?,
    val timestamp: Long = System.currentTimeMillis(),
    val accountType: String, // DEMO or REAL or PUBLIC_MOCK
    val symbol: String, // R_100, etc.
    val contractType: String, // CALL or PUT
    val amount: Double,
    val duration: Int,
    val durationUnit: String, // t (ticks), s (seconds), m (minutes)
    val entryPrice: Double?,
    val exitPrice: Double?,
    val payout: Double?,
    val status: String // PENDING, WON, LOST, ERROR
)
