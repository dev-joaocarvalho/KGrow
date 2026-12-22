package com.kgrow.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import com.kgrow.app.widget.KGrowWidgets
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class Backup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val data: AppData,
    val settings: Settings,
)

/** Persistencia local em JSON, gravada de forma atomica. */
@OptIn(FlowPreview::class)
class Repository private constructor(context: Context) {

    companion object {
        @Volatile private var instance: Repository? = null

        /** Instância única, compartilhada entre a tela e os receivers de notificação. */
        fun get(context: Context): Repository =
            instance ?: synchronized(this) { instance ?: Repository(context.applicationContext).also { instance = it } }
    }

    private val appContext = context.applicationContext
    private val dir = context.filesDir
    private val dataFile = File(dir, "kgrow-data.json")
    private val settingsFile = File(dir, "kgrow-settings.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val _data = MutableStateFlow(load(dataFile) { json.decodeFromString<AppData>(it) } ?: initialData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val _settings = MutableStateFlow(whiteByDefault(load(settingsFile) { json.decodeFromString<Settings>(it) } ?: Settings()))
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    init {
        // Uma gravação que falha (ex.: armazenamento cheio) não pode derrubar o app nem parar as próximas
        _data.drop(1).debounce(250).onEach { runCatching { saveData() } }.launchIn(scope)
        _settings.drop(1).debounce(150).onEach { runCatching { saveSettings() } }.launchIn(scope)
        // Widgets acompanham qualquer mudança de dados ou de tema.
        merge(_data.drop(1).map { }, _settings.drop(1).map { })
            .debounce(1200)
            .onEach { runCatching { KGrowWidgets.refresh(appContext) } }
            .launchIn(scope)
    }

    private fun initialData() = AppData(
        routines = DailyPlanner.starterRoutines(),
        folders = listOf("Shape em V"),
    )

    private fun <T> load(file: File, parse: (String) -> T): T? = try {
        if (file.exists()) parse(file.readText()) else null
    } catch (_: Exception) {
        // Guarda o arquivo ilegível antes que a próxima gravação passe por cima dele
        runCatching { file.copyTo(File(file.parentFile, file.name + ".broken"), overwrite = true) }
        val bak = File(file.parentFile, file.name + ".bak")
        try { if (bak.exists()) parse(bak.readText()) else null } catch (_: Exception) { null }
    }

    /** Lê o valor atual já dentro da trava: uma gravação atrasada nunca sobrescreve uma mais nova. */
    @Synchronized
    private fun saveData() = write(dataFile, json.encodeToString(AppData.serializer(), _data.value))

    @Synchronized
    private fun saveSettings() = write(settingsFile, json.encodeToString(Settings.serializer(), _settings.value))

    private fun write(file: File, content: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(content)
        if (file.exists()) file.copyTo(File(file.parentFile, file.name + ".bak"), overwrite = true)
        if (!tmp.renameTo(file)) {
            file.writeText(content)
            tmp.delete()
        }
    }

    fun flush() {
        scope.launch {
            runCatching { saveData() }
            runCatching { saveSettings() }
        }
    }

    /** Grava na hora; usado fora da tela, quando o processo pode morrer logo em seguida. */
    fun flushNow() {
        runCatching { saveData() }
    }

    fun updateData(block: (AppData) -> AppData) = _data.update(block)
    fun updateSettings(block: (Settings) -> Settings) = _settings.update(block)

    fun exportJson(): String = json.encodeToString(Backup.serializer(), Backup(data = _data.value, settings = _settings.value))

    fun importJson(text: String) {
        val backup = json.decodeFromString(Backup.serializer(), text)
        _data.value = backup.data
        _settings.value = backup.settings.copy(onboarded = true, whiteDefault = true)
    }

    /**
     * O app começava no verde-limão e agora começa no branco. Quem ainda está no
     * verde antigo passa para o branco uma vez; escolher o verde depois continua valendo.
     */
    private fun whiteByDefault(s: Settings): Settings = when {
        s.whiteDefault -> s
        s.accent == LIME_ACCENT && !s.dynamicColor -> s.copy(accent = WHITE_ACCENT, whiteDefault = true)
        else -> s.copy(whiteDefault = true)
    }

    fun resetAll() {
        _data.value = initialData()
        _settings.value = Settings(onboarded = true)
    }
}
