package com.astra.mobile.memory

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AstraCloudSyncResult(
    val success: Boolean,
    val notes: List<String> = emptyList(),
    val message: String
)

class AstraCloudMemory {

    companion object {
        private const val BASE_URL =
            "https://sjqsfjuxyojtglfozdvx.supabase.co"

        private const val PUBLISHABLE_KEY =
            "sb_publishable_4s0sUhdOF6CEwurapRPm-g_vj77jfxX"
    }

    suspend fun sync(
        localNotes: List<String>,
        accessToken: String
    ): AstraCloudSyncResult = withContext(Dispatchers.IO) {

        if (accessToken.isBlank()) {
            return@withContext AstraCloudSyncResult(
                false,
                message = "Sessão não encontrada. Entre novamente."
            )
        }

        try {
            val userResponse = request(
                "/auth/v1/user",
                "GET",
                accessToken
            )

            val userId = JSONObject(userResponse).optString("id")

            if (userId.isBlank()) {
                throw IllegalStateException("Não foi possível identificar a conta.")
            }

            fun readCloudNotes(): List<String> {
                val response = request(
                    "/rest/v1/astra_memories?select=content&order=created_at.asc",
                    "GET",
                    accessToken
                )

                val array = JSONArray(response)
                return (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)
                        ?.optString("content")
                        ?.takeIf { it.isNotBlank() }
                }.distinct()
            }

            val cloudNotes = readCloudNotes()
            val missingNotes = localNotes
                .map { it.trim() }
                .filter { it.isNotBlank() && it !in cloudNotes }
                .distinct()

            if (missingNotes.isNotEmpty()) {
                val payload = JSONArray()

                missingNotes.forEach { note ->
                    payload.put(
                        JSONObject()
                            .put("user_id", userId)
                            .put("content", note)
                    )
                }

                request(
                    "/rest/v1/astra_memories",
                    "POST",
                    accessToken,
                    payload.toString()
                )
            }

            val updatedNotes = (cloudNotes + missingNotes).distinct()

            AstraCloudSyncResult(
                success = true,
                notes = updatedNotes,
                message = if (missingNotes.isEmpty()) {
                    "Memória sincronizada. Nenhuma anotação nova precisava ser enviada."
                } else {
                    "${missingNotes.size} anotação(ões) enviada(s) e memória sincronizada."
                }
            )

        } catch (error: Exception) {
            AstraCloudSyncResult(
                success = false,
                message = "Falha na sincronização: ${error.message ?: "erro de conexão"}"
            )
        }
    }

    private fun request(
        path: String,
        method: String,
        accessToken: String,
        body: String? = null
    ): String {

        val connection = URL("$BASE_URL$path")
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty("apikey", PUBLISHABLE_KEY)
            connection.setRequestProperty(
                "Authorization",
                "Bearer $accessToken"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Prefer", "return=minimal")

                connection.outputStream.use {
                    it.write(body.toByteArray(Charsets.UTF_8))
                }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream?.bufferedReader()?.use {
                it.readText()
            } ?: ""

            if (code !in 200..299) {
                throw IllegalStateException(
                    "Servidor respondeu HTTP $code: $response"
                )
            }

            return response

        } finally {
            connection.disconnect()
        }
    }
}
