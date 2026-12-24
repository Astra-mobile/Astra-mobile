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
    val notes: List<AstraNote> = emptyList(),
    val hiddenNoteIds: Set<String> = emptySet(),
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
        localNotes: List<AstraNote>,
        legacyHiddenContents: Set<String> = emptySet(),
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
                "/rest/v1/astra_memories?select=id,content&deleted_at=is.null&order=created_at.asc",
                "GET",
                accessToken
            )

            val deletedResponse = request(
                "/rest/v1/astra_memories?select=id,content&deleted_at=not.is.null",
                "GET",
                accessToken
            )

            val cloudNotes = readNotes(activeResponse)
            val deletedIds = readNotes(deletedResponse).map { it.id }.toSet()

            // Migra anotações antigas sem associar UUIDs ambiguamente.
            val cloudByContent = cloudNotes.groupBy { it.content }
            val claimedCloudIds = mutableSetOf<String>()

            val migratedLocal = localNotes.map { note ->
                if (!note.needsCloudMatch) {
                    note
                } else {
                    val candidates = cloudByContent[note.content].orEmpty()
                    val matchingCloud = candidates.singleOrNull()
                        ?.takeIf { it.id !in claimedCloudIds }

                    if (matchingCloud != null) {
                        claimedCloudIds.add(matchingCloud.id)
                        note.copy(
                            id = matchingCloud.id,
                            needsCloudMatch = false
                        )
                    } else {
                        note.copy(needsCloudMatch = false)
                    }
                }
            }

            // Migra exclusões locais antigas para os UUIDs correspondentes.
            val migratedHiddenIds = cloudNotes
                .filter { it.content in legacyHiddenContents }
                .map { it.id }
                .toSet()

            val activeIds = cloudNotes.map { it.id }.toSet()

            // Um UUID já excluído nunca deve ser recriado.
            val safeLocalNotes = migratedLocal.filter {
                it.content.isNotBlank() && it.id !in deletedIds
            }

            val missingNotes = safeLocalNotes.filter {
                it.id !in activeIds
            }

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
                            .put("id", note.id)
                            .put("user_id", userId)
                            .put("content", note.content)
                    )
                }

                request(
                    "/rest/v1/astra_memories",
                    "POST",
                    accessToken,
                    payload.toString()
                )
            }

            val updatedNotes = (cloudNotes + missingNotes)
                .distinctBy { it.id }

            AstraCloudSyncResult(
                success = true,
                notes = updatedNotes,
                hiddenNoteIds = migratedHiddenIds,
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
        noteId: String,
        accessToken: String
    ): AstraCloudDeleteResult = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || noteId.isBlank()) {
            return@withContext AstraCloudDeleteResult(
                false,
                "Sessão ou identificador da anotação inválido."
            )
        }

        try {
            val formatter = SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                Locale.US
            )
            formatter.timeZone = TimeZone.getTimeZone("UTC")
            val timestamp = formatter.format(Date())

            val encodedId = URLEncoder.encode(noteId, "UTF-8")

            val response = request(
                "/rest/v1/astra_memories?id=eq.$encodedId&deleted_at=is.null",
                "PATCH",
                accessToken,
                JSONObject()
                    .put("deleted_at", timestamp)
                    .toString(),
                "return=representation"
            )

            val changedRows = JSONArray(response)

            if (changedRows.length() != 1) {
                return@withContext AstraCloudDeleteResult(
                    false,
                    "Nenhum registro correspondente foi excluído. A anotação foi preservada."
                )
            }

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

    private fun readNotes(response: String): List<AstraNote> {
        val array = JSONArray(response)

        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { item ->
                val id = item.optString("id")
                val content = item.optString("content")

                if (id.isNotBlank() && content.isNotBlank()) {
                    AstraNote(
                        id = id,
                        content = content,
                        needsCloudMatch = false
                    )
                } else {
                    null
                }
            }
        }
    }

    private fun request(
        path: String,
        method: String,
        accessToken: String,
        body: String? = null,
        prefer: String = "return=minimal"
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
                connection.setRequestProperty("Prefer", prefer)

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
