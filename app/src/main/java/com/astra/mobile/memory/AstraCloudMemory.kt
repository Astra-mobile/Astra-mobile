package com.astra.mobile.memory

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class AstraCloudSyncResult(
    val success: Boolean,
    val notes: List<String> = emptyList(),
    val message: String
)

data class AstraCloudDeleteResult(
    val success: Boolean,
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
            val activeResponse = request(
                "/rest/v1/astra_memories?select=content&deleted_at=is.null&order=created_at.asc",
                "GET",
                accessToken
            )

            val deletedResponse = request(
                "/rest/v1/astra_memories?select=content&deleted_at=not.is.null",
                "GET",
                accessToken
            )

            val cloudNotes = readNotes(activeResponse)
            val deletedNotes = readNotes(deletedResponse).toSet()

            val safeLocalNotes = localNotes
                .map { it.trim() }
                .filter { it.isNotBlank() && it !in deletedNotes }
                .distinct()

            val missingNotes = safeLocalNotes
                .filter { it !in cloudNotes }

            if (missingNotes.isNotEmpty()) {
                val userResponse = request(
                    "/auth/v1/user",
                    "GET",
                    accessToken
                )

                val userId = JSONObject(userResponse).optString("id")

                if (userId.isBlank()) {
                    throw IllegalStateException(
                        "Não foi possível identificar a conta."
                    )
                }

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

    suspend fun deleteCloudNote(
        content: String,
        accessToken: String
    ): AstraCloudDeleteResult = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || content.isBlank()) {
            return@withContext AstraCloudDeleteResult(
                false,
                "Sessão ou anotação inválida."
            )
        }

        try {
            val encodedContent = URLEncoder.encode(content, "UTF-8").replace("+", "%20")
            val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            formatter.timeZone = TimeZone.getTimeZone("UTC")
            val timestamp = formatter.format(Date())

            request(
                "/rest/v1/astra_memories?content=eq.$encodedContent&deleted_at=is.null",
                "PATCH",
                accessToken,
                JSONObject()
                    .put("deleted_at", timestamp)
                    .toString()
            )

            AstraCloudDeleteResult(
                true,
                "Exclusão registrada na nuvem."
            )
        } catch (error: Exception) {
            AstraCloudDeleteResult(
                false,
                "Não foi possível excluir na nuvem: ${error.message ?: "erro de conexão"}"
            )
        }
    }

    private fun readNotes(response: String): List<String> {
        val array = JSONArray(response)

        return (0 until array.length())
            .mapNotNull { index ->
                array.optJSONObject(index)
                    ?.optString("content")
                    ?.takeIf { it.isNotBlank() }
            }
            .distinct()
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
