package com.astra.mobile.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class AstraBackendStatus(
    val online: Boolean,
    val aiConfigured: Boolean,
    val message: String
)

object AstraBackend {

    private const val BASE_URL =
        "https://astra-mobile-yjj1.onrender.com"

    suspend fun checkHealth(): AstraBackendStatus =
        withContext(Dispatchers.IO) {

            var connection: HttpURLConnection? = null

            try {
                connection = URL("$BASE_URL/health")
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000

                val responseCode = connection.responseCode

                if (responseCode != 200) {
                    return@withContext AstraBackendStatus(
                        false,
                        false,
                        "Servidor respondeu com HTTP $responseCode"
                    )
                }

                val response = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                val aiConfigured =
                    response.contains("\"aiConfigured\":true")

                AstraBackendStatus(
                    online = response.contains("\"status\":\"online\""),
                    aiConfigured = aiConfigured,
                    message = if (aiConfigured) {
                        "Servidor online. IA configurada."
                    } else {
                        "Servidor online. IA aguardando configuração."
                    }
                )

            } catch (e: Exception) {
                AstraBackendStatus(
                    false,
                    false,
                    "Não foi possível conectar ao servidor."
                )
            } finally {
                connection?.disconnect()
            }
        }
}
