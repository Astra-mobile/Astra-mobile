package com.astra.mobile

import kotlinx.coroutines.launch

import com.astra.mobile.auth.AstraAuth
import com.astra.mobile.auth.AstraAccessGate
import com.astra.mobile.memory.AstraCloudMemory
import com.astra.mobile.memory.AstraNote

import com.astra.mobile.network.AstraBackend

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private val Night = Color(0xFF090611)
private val Panel = Color(0xFF171126)
private val Violet = Color(0xFF9B6BFF)
private val Lilac = Color(0xFFD8C5FF)

/** Local, user-controlled persistence. No hidden collection or background access. */
private class AstraMemory(context: Context) {
    private val prefs = context.getSharedPreferences("astra_memory", Context.MODE_PRIVATE)
    fun getTasks() = prefs.getStringSet("tasks", setOf("Definir prioridades do dia", "Avançar em Mundo das Fendas"))!!.toList()
    fun getMessages() = prefs.getString("chat_history", null)?.split("\n---ASTRA-MSG---\n")?.filter { it.isNotBlank() }
        ?: listOf("Astra: Olá! Estou em modo local. Posso organizar tarefas e guardar preferências neste aparelho.")
    fun saveMessages(messages: List<String>) { prefs.edit().putString("chat_history", messages.takeLast(100).joinToString("\n---ASTRA-MSG---\n")).apply() }
    fun saveTasks(tasks: List<String>) { prefs.edit().putStringSet("tasks", tasks.toSet()).apply() }
    fun getNotes() = prefs.getStringSet("notes", emptySet())!!.toList()

    fun getAstraNotes(): List<AstraNote> {
        fun parseNotes(json: String): List<AstraNote>? {
            return try {
                val array = JSONArray(json)
                val parsed = (0 until array.length()).map { index ->
                    val item = array.optJSONObject(index)
                        ?: throw IllegalArgumentException("Anotação inválida")

                    val content = item.optString("content")
                    val id = item.optString("id")

                    if (content.isBlank() || id.isBlank()) {
                        throw IllegalArgumentException("Anotação sem ID ou conteúdo")
                    }

                    AstraNote(
                        id = id,
                        content = content,
                        needsCloudMatch = item.optBoolean("needsCloudMatch", false)
                    )
                }

                if (parsed.map { it.id }.distinct().size != parsed.size) {
                    throw IllegalArgumentException("UUID duplicado")
                }

                parsed
            } catch (_: Exception) {
                null
            }
        }

        val stored = prefs.getString("notes_v2", null)
        if (stored != null) {
            parseNotes(stored)?.let { return it }
        }

        val backup = prefs.getString("notes_v2_backup", null)
        if (backup != null) {
            parseNotes(backup)?.let {
                saveAstraNotes(it)
                return it
            }
        }

        val legacy = prefs.getStringSet("notes", emptySet())
            ?.toList()
            .orEmpty()
            .map { AstraNote(content = it, needsCloudMatch = true) }

        saveAstraNotes(legacy)
        return legacy
    }

    fun saveAstraNotes(notes: List<AstraNote>) {
        val array = JSONArray()
        notes.forEach { note ->
            array.put(
                JSONObject()
                    .put("id", note.id)
                    .put("content", note.content)
                    .put("needsCloudMatch", note.needsCloudMatch)
            )
        }
        val previous = prefs.getString("notes_v2", null)
        val editor = prefs.edit()

        val previousIsValid = previous?.let {
            try {
                val oldArray = JSONArray(it)
                val oldIds = mutableListOf<String>()
                for (index in 0 until oldArray.length()) {
                    val item = oldArray.optJSONObject(index)
                        ?: throw IllegalArgumentException("Anotação inválida")

                    val id = item.optString("id")
                    val content = item.optString("content")

                    if (id.isBlank() || content.isBlank()) {
                        throw IllegalArgumentException("Anotação sem ID ou conteúdo")
                    }

                    oldIds.add(id)
                }
                oldIds.distinct().size == oldIds.size
            } catch (_: Exception) {
                false
            }
        } ?: false

        if (previousIsValid) {
            editor.putString("notes_v2_backup", previous)
        } else if (prefs.getString("notes_v2_backup", null) == null) {
            editor.putString("notes_v2_backup", array.toString())
        }

        editor
            .putString("notes_v2", array.toString())
            .remove("notes")
            .apply()
    }
    fun saveNotes(notes: List<String>) { prefs.edit().putStringSet("notes", notes.toSet()).apply() }
    // Chaves antigas mantidas temporariamente para migração.
    fun getLocallyHiddenNotes(): Set<String> =
        prefs.getStringSet("locally_hidden_notes", emptySet())?.toSet() ?: emptySet()

    fun clearLegacyHiddenNotes() {
        prefs.edit().remove("locally_hidden_notes").apply()
    }

    fun getLocallyHiddenNoteIds(): Set<String> =
        prefs.getStringSet("locally_hidden_note_ids", emptySet())?.toSet() ?: emptySet()

    fun saveLocallyHiddenNoteIds(ids: Set<String>) {
        prefs.edit().putStringSet("locally_hidden_note_ids", ids.toSet()).apply()
    }

    fun getSyncedNoteIds(): Set<String> =
        prefs.getStringSet("synced_note_ids", emptySet())?.toSet() ?: emptySet()

    fun saveSyncedNoteIds(ids: Set<String>) {
        prefs.edit().putStringSet("synced_note_ids", ids.toSet()).apply()
    }
    fun getLastSyncAt(): Long = prefs.getLong("last_sync_at", 0L)
    fun saveLastSyncAt(timestamp: Long) { prefs.edit().putLong("last_sync_at", timestamp).apply() }
    fun getLearnedCount() = prefs.getInt("learned", 0)
    fun learn() { prefs.edit().putInt("learned", getLearnedCount() + 1).apply() }
    fun getStyle() = prefs.getString("style", "Equilibrado") ?: "Equilibrado"
    fun setStyle(style: String) { prefs.edit().putString("style", style).apply() }
    fun reset() { prefs.edit().clear().apply() }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val memory = AstraMemory(this)
        setContent {
            val auth = remember { AstraAuth(applicationContext) }
            AstraAccessGate(auth) { onLogout ->
                AstraApp(memory, auth, onLogout)
            }
        }
    }
}

@Composable
private fun AstraApp(memory: AstraMemory, auth: AstraAuth, onLogout: () -> Unit) {
    var page by remember { mutableStateOf("Início") }
    var message by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(memory.getMessages()) }
    var tasks by remember { mutableStateOf(memory.getTasks()) }
    var notes by remember { mutableStateOf(memory.getAstraNotes()) }
    var legacyHiddenNotes by remember { mutableStateOf(memory.getLocallyHiddenNotes()) }
    var localHiddenNotes by remember { mutableStateOf(memory.getLocallyHiddenNoteIds()) }
    var noteToDelete by remember { mutableStateOf<AstraNote?>(null) }
    var deletingNote by remember { mutableStateOf(false) }
    var newTask by remember { mutableStateOf("") }
    var newNote by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(memory.getStyle()) }
    var learned by remember { mutableIntStateOf(memory.getLearnedCount()) }
    val cloudMemory = remember { AstraCloudMemory() }
    val scope = rememberCoroutineScope()
    var syncing by remember { mutableStateOf(false) }
    var syncMessage by remember { mutableStateOf("Memória na nuvem ainda não sincronizada.") }
    var lastSyncAt by remember { mutableStateOf(memory.getLastSyncAt()) }
    var syncedNotes by remember { mutableStateOf(memory.getSyncedNoteIds()) }
    val pendingChanges = notes.map { it.id }.toSet() != syncedNotes
    var backendStatus by remember { mutableStateOf<com.astra.mobile.network.AstraBackendStatus?>(null) }
    var checkingBackend by remember { mutableStateOf(false) }
    var refreshBackend by remember { mutableIntStateOf(0) }

    fun addLearning(note: String) {
        val updated = (notes + AstraNote(content = note))
            .distinctBy { it.content }
            .takeLast(100)
        notes = updated
        memory.saveAstraNotes(updated)
        memory.learn()
        learned = memory.getLearnedCount()
    }

    LaunchedEffect(refreshBackend) {
        checkingBackend = true
        backendStatus = AstraBackend.checkHealth()
        checkingBackend = false
    }

    if (noteToDelete != null) {
        val targetNote = noteToDelete!!
        AlertDialog(
            onDismissRequest = {
                if (!deletingNote) noteToDelete = null
            },
            title = { Text("Excluir anotação?") },
            text = {
                Column {
                    Text("Escolha onde deseja excluir esta anotação.")
                    Spacer(Modifier.height(8.dp))
                    Text(targetNote.content, color = Lilac)
                    if (deletingNote) {
                        Spacer(Modifier.height(8.dp))
                        Text("Processando exclusão...", color = Lilac)
                    }
                }
            },
            confirmButton = {
                Column {
                    TextButton(
                        enabled = !deletingNote,
                        onClick = {
                            notes = notes.filterNot { it.id == targetNote.id }
                            memory.saveAstraNotes(notes)
                            localHiddenNotes = localHiddenNotes + targetNote.id
                            memory.saveLocallyHiddenNoteIds(localHiddenNotes)
                            syncedNotes = syncedNotes - targetNote.id
                            memory.saveSyncedNoteIds(syncedNotes)
                            noteToDelete = null
                            syncMessage = "Anotação removida somente deste dispositivo."
                        }
                    ) {
                        Text("Somente neste dispositivo", color = Lilac)
                    }
                    TextButton(
                        enabled = !deletingNote,
                        onClick = {
                            deletingNote = true
                            scope.launch {
                                try {
                                    val refreshed = auth.refreshSession()
                                    val validToken = refreshed.accessToken ?: auth.getAccessToken()

                                    if (validToken == null) {
                                        syncMessage = "Sessão inválida. A anotação não foi excluída."
                                    } else {
                                        val result = cloudMemory.deleteCloudNote(targetNote.id, validToken)
                                        syncMessage = result.message

                                        if (result.success) {
                                            notes = notes.filterNot { it.id == targetNote.id }
                                            memory.saveAstraNotes(notes)
                                            syncedNotes = syncedNotes - targetNote.id
                                            memory.saveSyncedNoteIds(syncedNotes)
                                            localHiddenNotes = localHiddenNotes - targetNote.id
                                            memory.saveLocallyHiddenNoteIds(localHiddenNotes)
                                            noteToDelete = null
                                        }
                                    }
                                } catch (error: Exception) {
                                    syncMessage = "Erro inesperado: ${error.message ?: "falha na exclusão"}"
                                } finally {
                                    deletingNote = false
                                }
                            }
                        }
                    ) {
                        Text("Neste dispositivo e na nuvem", color = Violet)
                    }
                    TextButton(
                        enabled = !deletingNote,
                        onClick = { noteToDelete = null }
                    ) {
                        Text("Cancelar", color = Color.Gray)
                    }
                }
            }
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Violet, background = Night, surface = Panel)) {
        Scaffold(containerColor = Night, bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = Lilac) {
                listOf("Início", "Conversar", "Tarefas", "Evolução", "Ajustes").forEach { item ->
                    NavigationBarItem(selected = page == item, onClick = { page = item }, icon = {
                        Text(when(item) { "Início" -> "⌂"; "Conversar" -> "✧"; "Tarefas" -> "✓"; "Evolução" -> "↗"; else -> "⚙" }, fontSize = 18.sp)
                    }, label = { Text(item, fontSize = 10.sp) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Lilac, selectedTextColor = Lilac, indicatorColor = Color(0xFF38245B), unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray))
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Brush.verticalGradient(listOf(Color(0xFF160D28), Night))).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Brush.linearGradient(listOf(Violet, Color(0xFF5425A8))), CircleShape), contentAlignment = Alignment.Center) { Text("A", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column { Text("ASTRA", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 20.sp); Text("Assistente pessoal adaptável", color = Lilac, fontSize = 11.sp) }
                    Spacer(Modifier.weight(1f)); Text("1.4 • Evolutivo", color = Color.LightGray, fontSize = 10.sp)
                }
                Spacer(Modifier.height(20.dp))
                when(page) {
                    "Início" -> {
                        Text("Vamos avançar?", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Text("Seu espaço de organização e evolução", color = Lilac, fontSize = 13.sp)
                        Spacer(Modifier.height(18.dp))
                        Card(
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("CONEXÃO ASTRA", color = Lilac, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        val statusColor = when {
                            backendStatus == null || checkingBackend -> Color.LightGray
                            backendStatus!!.online && backendStatus!!.aiConfigured -> Color(0xFF69D69B)
                            backendStatus!!.online -> Color(0xFFFFC857)
                            else -> Color(0xFFFF7373)
                        }
                        val statusText = when {
                            checkingBackend -> "Verificando servidor..."
                            backendStatus == null -> "Aguardando verificação"
                            !backendStatus!!.online -> "Servidor offline"
                            backendStatus!!.aiConfigured -> "Servidor online • IA configurada"
                            else -> "Servidor online • IA não configurada"
                        }
                        Text(statusText, color = statusColor, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            backendStatus?.message ?: "Conectando ao backend do Astra.",
                            color = Lilac,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { refreshBackend++ },
                            enabled = !checkingBackend
                        ) {
                            Text("Atualizar conexão", color = Lilac)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp)) {
                                Text("✧  NÚCLEO ASTRA", color = Lilac, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                                Spacer(Modifier.height(8.dp)); Text("Aprendo com as preferências que você escolhe salvar. Você mantém o controle da memória e das atualizações.", color = Color.White, fontSize = 15.sp)
                                Spacer(Modifier.height(12.dp)); Button(onClick = { page = "Conversar" }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("Conversar") }
                            }
                        }
                        Spacer(Modifier.height(16.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SummaryCard("Tarefas", tasks.size.toString(), Modifier.weight(1f))
                            SummaryCard("Memórias", notes.size.toString(), Modifier.weight(1f))
                            SummaryCard("Aprendizados", learned.toString(), Modifier.weight(1f))
                        }
                    }
                    "Conversar" -> {
                        Text("Converse comigo", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Modo local: histórico salvo neste aparelho. A IA online será conectada por backend seguro em uma próxima versão.", color = Lilac, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            items(messages) { line -> Surface(color = Panel, shape = RoundedCornerShape(15.dp)) { Text(line, Modifier.padding(13.dp), color = Color.White) } }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = message, onValueChange = { message = it }, modifier = Modifier.weight(1f), placeholder = { Text("Escreva para Astra…") }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Violet, unfocusedBorderColor = Color.Gray))
                            Spacer(Modifier.width(6.dp)); Button(onClick = {
                                if (message.isNotBlank()) {
                                    val sent = message.trim()
                                    val lower = sent.lowercase()
                                    val reply = when {
                                        lower.startsWith("adicionar tarefa:") || lower.startsWith("criar tarefa:") -> {
                                            val task = sent.substringAfter(":").trim()
                                            if (task.isNotBlank()) { tasks = (tasks + task).distinct(); memory.saveTasks(tasks); "Astra: Tarefa adicionada: $task" }
                                            else "Astra: Escreva o nome da tarefa depois dos dois-pontos."
                                        }
                                        lower == "minhas tarefas" || lower == "listar tarefas" -> if (tasks.isEmpty()) "Astra: Você não tem tarefas pendentes." else "Astra: Suas tarefas: " + tasks.joinToString("; ")
                                        lower.startsWith("lembrar:") || lower.startsWith("salvar memória:") -> {
                                            val note = sent.substringAfter(":").trim()
                                            if (note.isNotBlank()) { addLearning(note); "Astra: Salvei esta informação na memória local: $note" }
                                            else "Astra: Diga o que devo guardar depois dos dois-pontos."
                                        }
                                        lower.contains("ajuda") -> "Astra: Posso ajudar localmente. Experimente ‘adicionar tarefa: estudar’, ‘minhas tarefas’ ou ‘lembrar: minha prioridade é...’."
                                        else -> "Astra: Recebi sua mensagem. Ainda estou no modo local, sem um modelo de IA conectado. Posso executar comandos de tarefas e guardar memórias escolhidas por você."
                                    }
                                    messages = (messages + "Você: $sent" + reply).takeLast(100)
                                    memory.saveMessages(messages)
                                    message = ""
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("Enviar") }
                        }
                    }
                    "Tarefas" -> {
                        Text("Minhas tarefas", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newTask, onValueChange = { newTask = it }, modifier = Modifier.weight(1f), placeholder = { Text("Adicionar tarefa…") }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Violet, unfocusedBorderColor = Color.Gray))
                            Spacer(Modifier.width(6.dp)); Button(onClick = { if(newTask.isNotBlank()) { tasks = tasks + newTask.trim(); memory.saveTasks(tasks); newTask = "" } }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("+") }
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyColumn { items(tasks) { task -> Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Panel)) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { Text(task, Modifier.weight(1f), color = Color.White); TextButton(onClick = { tasks = tasks.filterNot { it == task }; memory.saveTasks(tasks) }) { Text("Concluir", color = Lilac) } } } } }
                    }
                    "Evolução" -> {
                        Text("Núcleo evolutivo", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Personalização progressiva, com memória transparente e controle do usuário.", color = Lilac, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(15.dp)) {
                            Text("ESTILO DE RESPOSTA", color = Lilac, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            listOf("Direto", "Equilibrado", "Detalhado").forEach { option -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = style == option, onClick = { style = option; memory.setStyle(option); addLearning("Preferência de comunicação: $option") }, colors = RadioButtonDefaults.colors(selectedColor = Violet)); Text(option, color = Color.White) } }
                        } }
                        Spacer(Modifier.height(10.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(15.dp)) {
                            Text("MEMÓRIA QUE VOCÊ ESCOLHE SALVAR", color = Lilac, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            OutlinedTextField(value = newNote, onValueChange = { newNote = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Ex.: estou trabalhando no projeto X") }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Violet, unfocusedBorderColor = Color.Gray))
                            Button(onClick = { if(newNote.isNotBlank()) { addLearning(newNote.trim()); newNote = "" } }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("Salvar aprendizado") }
                            notes.forEach { note ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "• ${note.content}",
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { noteToDelete = note },
                                        enabled = !deletingNote
                                    ) {
                                        Text("Excluir", color = Lilac)
                                    }
                                }
                            }
                            if(notes.isEmpty()) Text("Nenhuma memória personalizada ainda.", color = Color.Gray, fontSize = 12.sp)
                        } }
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.padding(15.dp)) {
                                Text("MEMÓRIA NA NUVEM", color = Lilac, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Sincronize manualmente suas anotações com sua conta Astra. A primeira sincronização enviará as anotações locais existentes.",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        val token = auth.getAccessToken()
                                        if (token == null) {
                                            syncMessage = "Sessão não encontrada. Entre novamente."
                                        } else {
                                            syncing = true
                                            syncMessage = "Sincronizando memória..."
                                            scope.launch {
                                                val refreshed = auth.refreshSession()
                                                val validToken = refreshed.accessToken ?: auth.getAccessToken()
                                                if (validToken == null) {
                                                    syncMessage = "Não foi possível validar sua sessão. Entre novamente."
                                                } else {
                                                    val result = cloudMemory.sync(
                                                                    notes,
                                                                    legacyHiddenContents = legacyHiddenNotes,
                                                                    accessToken = validToken
                                                                )
                                                                if (result.success) {
                                                                    localHiddenNotes = localHiddenNotes + result.hiddenNoteIds
                                                                    memory.saveLocallyHiddenNoteIds(localHiddenNotes)

                                                                    val visibleNotes = result.notes.filterNot {
                                                                        it.id in localHiddenNotes
                                                                    }
                                                                    notes = visibleNotes
                                                                    memory.saveAstraNotes(visibleNotes)

                                                                    syncedNotes = visibleNotes.map { it.id }.toSet()
                                                                    memory.saveSyncedNoteIds(syncedNotes)
                                                        val now = System.currentTimeMillis()
                                                        memory.saveLastSyncAt(now)
                                                        lastSyncAt = now
                                                    }
                                                    syncMessage = result.message
                                                }
                                                syncing = false
                                            }
                                        }
                                    },
                                    enabled = !syncing,
                                    colors = ButtonDefaults.buttonColors(containerColor = Violet)
                                ) {
                                    Text(if (syncing) "Sincronizando..." else "Sincronizar com a nuvem")
                                }
                                Text(syncMessage, color = Lilac, fontSize = 12.sp)
                                Text(
                                    if (pendingChanges) "Estado: alterações locais pendentes."
                                    else if (lastSyncAt > 0L) "Estado: sincronizado."
                                    else "Estado: aguardando primeira sincronização.",
                                    color = if (pendingChanges) Color(0xFFFFCC80) else Lilac,
                                    fontSize = 12.sp
                                )
                                Text(
                                    if (lastSyncAt > 0L) "Última sincronização: " +
                                        android.text.format.DateFormat.format("dd/MM/yyyy HH:mm", lastSyncAt)
                                    else "Última sincronização: nenhuma.",
                                    color = Color.LightGray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Text("O que evolui agora: preferências e memória local. Novas capacidades chegam por atualizações verificadas do aplicativo, não por alterações ocultas no próprio código.", color = Color.LightGray, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                    }
                    else -> {
                        Text("Configurações", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(15.dp)) {
                            Text("Privacidade e segurança", color = Lilac, fontWeight = FontWeight.Bold)
                            Text("Esta versão não acessa contatos, microfone, localização nem outros aplicativos. Dados ficam no armazenamento privado do app. Nenhuma atualização é instalada sem confirmação do Android.", color = Color.White, fontSize = 13.sp)
                        } }
                        Spacer(Modifier.height(10.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Panel)) { Column(Modifier.padding(15.dp)) {
                            Text("Manutenção da memória", color = Lilac, fontWeight = FontWeight.Bold)
                            Text("Você pode apagar os dados locais do Astra. Esta ação não pode ser desfeita.", color = Color.White, fontSize = 12.sp)
                            var confirm by remember { mutableStateOf(false) }
                            TextButton(onClick = { confirm = true }) { Text("Apagar memória e tarefas", color = Lilac) }
                            if(confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Apagar dados locais?") }, text = { Text("Tarefas, preferências e memórias salvas serão apagadas.") }, confirmButton = { TextButton(onClick = { memory.reset(); tasks = emptyList(); notes = emptyList(); legacyHiddenNotes = emptySet(); localHiddenNotes = emptySet(); syncedNotes = emptySet(); style = "Equilibrado"; learned = 0; confirm = false }) { Text("Apagar") } }, dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } })
                        } }
                        Spacer(Modifier.height(10.dp)); Button(onClick = onLogout, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("Sair da conta") }
                              Spacer(Modifier.height(8.dp))
                              Text("Astra Mobile 1.4 • núcleo adaptável local", color = Color.Gray, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp)) { Text(title, color = Lilac, fontSize = 11.sp); Spacer(Modifier.height(5.dp)); Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    }
}
