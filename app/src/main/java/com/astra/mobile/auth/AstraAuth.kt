package com.astra.mobile.auth

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AstraAuthResult(
    val success: Boolean,
    val message: String,
    val accessToken: String? = null
)

class AstraAuth(context: Context) {

    private val session = AstraSession(context.applicationContext)

    companion object {
        private const val BASE_URL =
            "https://sjqsfjuxyojtglfozdvx.supabase.co"

        private const val PUBLISHABLE_KEY =
            "sb_publishable_4s0sUhdOF6CEwurapRPm-g_vj77jfxX"
    }

    suspend fun signUp(email: String, password: String): AstraAuthResult =
        request(
            endpoint = "/auth/v1/signup",
            email = email,
            password = password,
            saveSession = true
        )

    suspend fun signIn(email: String, password: String): AstraAuthResult =
        request(
            endpoint = "/auth/v1/token?grant_type=password",
            email = email,
            password = password,
            saveSession = true
        )

    suspend fun refreshSession(): AstraAuthResult =
        withContext(Dispatchers.IO) {
            val refreshToken = session.getRefreshToken()
                ?: return@withContext AstraAuthResult(
                    false,
                    "Nenhuma sessão disponível."
                )

            try {
                val connection = URL(
                    "$BASE_URL/auth/v1/token?grant_type=refresh_token"
                ).openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.doOutput = true
                connection.setRequestProperty("apikey", PUBLISHABLE_KEY)
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                val body = JSONObject()
                    .put("refresh_token", refreshToken)
                    .toString()

                connection.outputStream.use {
                    it.write(body.toByteArray())
                }

                val code = connection.responseCode
                val stream = if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val response = stream.bufferedReader().use {
                    it.readText()
                }

                connection.disconnect()

                if (code !in 200..299) {
                    session.clear()
                    return@withContext AstraAuthResult(
                        false,
                        "Não foi possível renovar a sessão."
                    )
                }

                val json = JSONObject(response)
                val access = json.optString("access_token")
                val refresh = json.optString("refresh_token")

                if (access.isBlank() || refresh.isBlank()) {
                    session.clear()
                    return@withContext AstraAuthResult(
                        false,
                        "Resposta de sessão inválida."
                    )
                }

                session.save(access, refresh)

                AstraAuthResult(
                    true,
                    "Sessão renovada.",
                    access
                )
            } catch (_: Exception) {
                AstraAuthResult(
                    false,
                    "Falha de conexão ao renovar a sessão."
                )
            }
        }

    fun getAccessToken(): String? = session.getAccessToken()

    fun signOut() {
        session.clear()
    }

    private suspend fun request(
        endpoint: String,
        email: String,
        password: String,
        saveSession: Boolean
    ): AstraAuthResult = withContext(Dispatchers.IO) {
        if (email.isBlank() || password.length < 6) {
            return@withContext AstraAuthResult(
                false,
                "Informe um e-mail válido e uma senha com pelo menos 6 caracteres."
            )
        }

        try {
            val connection = URL("$BASE_URL$endpoint")
                .openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true

            connection.setRequestProperty("apikey", PUBLISHABLE_KEY)
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            val body = JSONObject()
                .put("email", email.trim())
                .put("password", password)
                .toString()

            connection.outputStream.use {
                it.write(body.toByteArray())
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream.bufferedReader().use {
                it.readText()
            }

            connection.disconnect()

            val json = JSONObject(response)

            if (code !in 200..299) {
                val message = json.optString(
                    "msg",
                    json.optString(
                        "message",
                        json.optString(
                            "error_description",
                            "Não foi possível autenticar."
                        )
                    )
                )

                return@withContext AstraAuthResult(
                    false,
                    message
                )
            }

            val access = json.optString("access_token")
            val refresh = json.optString("refresh_token")

            if (access.isNotBlank() && refresh.isNotBlank() && saveSession) {
                session.save(access, refresh)

                return@withContext AstraAuthResult(
                    true,
                    "Autenticação concluída.",
                    access
                )
            }

            AstraAuthResult(
                true,
                "Cadastro recebido. Verifique seu e-mail para confirmar a conta."
            )
        } catch (_: Exception) {
            AstraAuthResult(
                false,
                "Não foi possível conectar ao serviço de autenticação."
            )
        }
    }
}
