package com.example.data.repository

import android.util.Log
import com.example.data.database.ConfigDao
import com.example.data.database.ConfigEntity
import com.example.data.database.TradeDao
import com.example.data.database.TradeEntity
import com.example.data.database.SignalDao
import com.example.data.database.SignalEntity
import kotlinx.coroutines.flow.Flow

class DerivRepository(
    private val configDao: ConfigDao,
    private val tradeDao: TradeDao,
    private val signalDao: SignalDao
) {
    val allTradesFlow: Flow<List<TradeEntity>> = tradeDao.getAllTradesFlow()
    val allSignalsFlow: Flow<List<SignalEntity>> = signalDao.getAllSignalsFlow()
    val configFlow: Flow<List<ConfigEntity>> = configDao.getAllFlow()

    suspend fun insertSignal(signal: SignalEntity): Long {
        return signalDao.insertSignal(signal)
    }

    suspend fun updateSignal(signal: SignalEntity) {
        signalDao.updateSignal(signal)
    }

    suspend fun deleteSignalById(id: Long) {
        signalDao.deleteSignalById(id)
    }

    suspend fun clearAllSignals() {
        signalDao.clearAllSignals()
    }

    suspend fun getSignalById(id: Long): SignalEntity? {
        return signalDao.getSignalById(id)
    }

    suspend fun getSignalByContractId(contractId: Long): SignalEntity? {
        return signalDao.getSignalByContractId(contractId)
    }

    suspend fun getPendingSignals(): List<SignalEntity> {
        return signalDao.getPendingSignals()
    }

    suspend fun hasSignalAtTime(timeMillis: Long): Boolean {
        return signalDao.hasSignalAtTime(timeMillis)
    }

    suspend fun getSetting(key: String, defaultValue: String): String {
        return configDao.getByKey(key)?.value ?: defaultValue
    }

    suspend fun saveSetting(key: String, value: String) {
        configDao.insert(ConfigEntity(key, value))
    }

    suspend fun insertTrade(trade: TradeEntity): Long {
        return tradeDao.insertTrade(trade)
    }

    suspend fun updateTrade(trade: TradeEntity) {
        tradeDao.updateTrade(trade)
    }

    suspend fun getTradeByContractId(contractId: Long): TradeEntity? {
        return tradeDao.getTradeByContractId(contractId)
    }

    suspend fun clearAllTrades() {
        tradeDao.clearAllTrades()
    }

    suspend fun prePopulateConfig() {
        val keys = listOf("app_id", "client_id", "token", "demo_account_id", "real_account_id")
        for (key in keys) {
            val existing = configDao.getByKey(key)
            if (existing == null) {
                val value = when(key) {
                    "app_id" -> "33xKfaBXs7JCYBMrC9DDr"
                    "client_id" -> "019e5cb4-d753-77c5-a914-5184b11a3217"
                    "token" -> "pat_f2eae2b11fa21d258eea30d9bed1179c5f518ea59931d75292f745473a7ad9a4"
                    "demo_account_id" -> "DOT92445120"
                    "real_account_id" -> "ROT91262832"
                    else -> ""
                }
                configDao.insert(ConfigEntity(key, value))
                Log.d("DerivRep", "Pre-populated config: $key = $value")
            }
        }
    }
}
