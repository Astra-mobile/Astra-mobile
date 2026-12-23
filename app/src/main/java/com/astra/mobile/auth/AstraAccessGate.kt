package com.astra.mobile.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val AccessNight = Color(0xFF090611)
private val AccessPanel = Color(0xFF171126)
private val AccessViolet = Color(0xFF9B6BFF)
private val AccessLilac = Color(0xFFD8C5FF)

@Composable
fun AstraAccessGate(
    auth: AstraAuth,
    content: @Composable (onLogout: () -> Unit) -> Unit
) {
    var authenticated by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (auth.getAccessToken() != null) {
            authenticated = auth.refreshSession().success
        }
        checking = false
    }

    if (checking) {
        Box(
            Modifier.fillMaxSize().background(AccessNight),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = AccessViolet)
        }
    } else if (authenticated) {
        content(onLogout = {
            auth.signOut()
            authenticated = false
        })
    } else {
        AstraAccessScreen(
            auth = auth,
            onAuthenticated = { authenticated = true }
        )
    }
}

@Composable
private fun AstraAccessScreen(
    auth: AstraAuth,
    onAuthenticated: () -> Unit
) {
    var isLogin by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF211039), AccessNight)
                )
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(76.dp)
                .background(
                    Brush.linearGradient(
                        listOf(AccessViolet, Color(0xFF5425A8))
                    ),
                    RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "A",
                color = Color.White,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "ASTRA",
            color = Color.White,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 5.sp
        )

        Text(
            "Seu espaço pessoal começa aqui",
            color = AccessLilac,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(28.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = AccessPanel
            ),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    if (isLogin) "Entrar na sua conta"
                    else "Criar conta Astra",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(18.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("E-mail") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AccessViolet,
                        unfocusedBorderColor = Color.Gray
                    )
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("Senha") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = AccessViolet,
                        unfocusedBorderColor = Color.Gray
                    )
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (loading) return@Button

                        loading = true
                        feedback = ""

                        scope.launch {
                            val result = if (isLogin) {
                                auth.signIn(email, password)
                            } else {
                                auth.signUp(email, password)
                            }

                            loading = false
                            feedback = result.message

                            if (result.success &&
                                result.accessToken != null
                            ) {
                                onAuthenticated()
                            } else if (result.success && !isLogin) {
                                isLogin = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccessViolet
                    )
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            if (isLogin) "Entrar" else "Criar minha conta"
                        )
                    }
                }

                if (feedback.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        feedback,
                        color = AccessLilac,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                TextButton(
                    onClick = {
                        isLogin = !isLogin
                        feedback = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isLogin) "Ainda não tenho conta"
                        else "Já tenho uma conta",
                        color = AccessLilac
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "Acesso protegido • Astra Mobile",
            color = Color.Gray,
            fontSize = 11.sp
        )
    }
}
