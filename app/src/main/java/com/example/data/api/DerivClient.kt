package com.example.data.api

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

object DerivClient {
    private val client = OkHttpClient()
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    suspend fun getOtpUrl(
        appId: String,
        token: String,
        accountId: String,
        baseUrl: String = "https://api.derivws.com"
    ): String = withContext(Dispatchers.IO) {
        val url = "$baseUrl/trading/v1/options/accounts/$accountId/otp"
        val jsonBody = "{}"
        val request = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .addHeader("Deriv-App-ID", appId)
            .addHeader("Authorization", "Bearer $token")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errorBody = response.body?.string() ?: "Empty body"
                throw IOException("HTTP error ${response.code}: $errorBody")
            }
            val bodyString = response.body?.string() ?: throw IOException("Empty response body")
            Log.d("DerivClient", "OTP Response: $bodyString")
            
            val json = JSONObject(bodyString)
            val dataObj = json.getJSONObject("data")
            dataObj.getString("url")
        }
    }
}
