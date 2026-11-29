package com.calleserpis.elfonavidenyo.ui.screens.ideas

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.calleserpis.elfonavidenyo.R
import com.calleserpis.elfonavidenyo.data.datastore.IdeasUsageDataStore
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

@HiltViewModel
class IdeasViewModel @Inject constructor(
    private val ideasUsageDataStore: IdeasUsageDataStore,
) : ViewModel() {

    private val _state = MutableStateFlow(IdeasState())
    val state = _state.asStateFlow()

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val remoteConfig = Firebase.remoteConfig

    init {
        configureRemoteConfig()

        viewModelScope.launch {
            val usage = ideasUsageDataStore.getCurrentUsage()
            val remaining = (MAX_USES_PER_DAY - usage.usedCount).coerceAtLeast(0)
            _state.update {
                it.copy(
                    remainingUsesToday = remaining,
                    isUsageLoading = false,
                )
            }
        }
    }

    fun onInputChange(newText: String) {
        _state.update {
            it.copy(
                inputText = newText.take(MAX_IDEAS_INPUT_LENGTH),
                errorMessageResId = null,
            )
        }
    }

    fun onMagicClick(isOnline: Boolean) {
        if (_state.value.isLoading) return

        if (_state.value.isConfigLoading ||
            _state.value.isUsageLoading ||
            !_state.value.isFeatureEnabled
        ) {
            _state.update {
                it.copy(errorMessageResId = R.string.ideas_error_feature_disabled)
            }
            return
        }

        if (!isOnline) {
            _state.update {
                it.copy(
                    isLoading = false,
                    errorMessageResId = R.string.ideas_error_no_connection
                )
            }
            return
        }

        if (_state.value.remainingUsesToday <= 0) {
            // Ya no quedan usos hoy, no llamamos a la IA
            return
        }

        val materials = _state.value.inputText.trim()
        if (materials.isEmpty()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    errorMessageResId = R.string.ideas_error_empty_materials
                )
            }
            return
        }

        _state.update {
            it.copy(
                isLoading = true,
                errorMessageResId = null,
            )
        }

        viewModelScope.launch {
            try {
                val prompt = buildPrompt(materials)
                val usageAfterAttempt = ideasUsageDataStore.incrementUsage()
                val remaining =
                    (MAX_USES_PER_DAY - usageAfterAttempt.usedCount).coerceAtLeast(0)
                _state.update { it.copy(remainingUsesToday = remaining) }

                val responseSchema = Schema.obj(
                    mapOf(
                        "ideas" to Schema.array(
                            Schema.obj(
                                mapOf(
                                    "title" to Schema.string(),
                                    "description" to Schema.string(),
                                )
                            )
                        )
                    )
                )
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(
                        modelName = remoteConfig.getString(REMOTE_CONFIG_MODEL_NAME)
                            .ifBlank { DEFAULT_MODEL_NAME },
                        generationConfig = generationConfig {
                            maxOutputTokens = 512
                            responseMimeType = "application/json"
                            this.responseSchema = responseSchema
                        },
                    )

                val response = model.generateContent(prompt)
                val text = response.text.orEmpty().trim()

                if (text.isEmpty()) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            errorMessageResId = R.string.ideas_error_no_ideas
                        )
                    }
                    return@launch
                }

                val ideas = parseIdeas(text)

                _state.update {
                    it.copy(
                        isLoading = false,
                        ideas = ideas,
                        errorMessageResId = null,
                    )
                }
            } catch (e: Exception) {
                Log.e("IdeasViewModel", "Error al pedir ideas a los elfos", e)

                val errorDetails = e.fullMessage()
                val friendlyMessageResId = when {
                    errorDetails.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                            errorDetails.contains("429", ignoreCase = true) ||
                            errorDetails.contains("quota", ignoreCase = true) ->
                        R.string.ideas_error_quota_exhausted

                    errorDetails.contains("Default FirebaseApp is not initialized", ignoreCase = true) ||
                            errorDetails.contains("NO_APP", ignoreCase = true) ->
                        R.string.ideas_error_firebase_not_configured

                    errorDetails.contains("model", ignoreCase = true) &&
                            errorDetails.contains("not found", ignoreCase = true) ->
                        R.string.ideas_error_model_not_found

                    errorDetails.contains("app check", ignoreCase = true) ||
                            errorDetails.contains("app attestation", ignoreCase = true) ||
                            errorDetails.contains("app verification", ignoreCase = true) ||
                            errorDetails.contains("app not verified", ignoreCase = true) ||
                            errorDetails.contains("PERMISSION_DENIED", ignoreCase = true) ||
                            errorDetails.contains("UNAUTHENTICATED", ignoreCase = true) ||
                            errorDetails.contains("403", ignoreCase = true) ->
                        R.string.ideas_error_app_verification

                    else ->
                        R.string.ideas_error_generic
                }

                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessageResId = friendlyMessageResId
                    )
                }
            }
        }
    }

    private fun configureRemoteConfig() {
        remoteConfig.setConfigSettingsAsync(
            remoteConfigSettings {
                minimumFetchIntervalInSeconds = REMOTE_CONFIG_FETCH_INTERVAL_SECONDS
                fetchTimeoutInSeconds = REMOTE_CONFIG_FETCH_TIMEOUT_SECONDS
            }
        )
        remoteConfig.setDefaultsAsync(
            mapOf(
                REMOTE_CONFIG_IDEAS_ENABLED to false,
                REMOTE_CONFIG_MODEL_NAME to DEFAULT_MODEL_NAME,
            )
        ).addOnCompleteListener {
            updateRemoteConfigState()
            remoteConfig.fetchAndActivate().addOnCompleteListener {
                updateRemoteConfigState()
            }
        }
    }

    private fun updateRemoteConfigState() {
        _state.update { state ->
            state.copy(
                isConfigLoading = false,
                isFeatureEnabled = remoteConfig.getBoolean(REMOTE_CONFIG_IDEAS_ENABLED),
            )
        }
    }

    private fun buildPrompt(materials: String): String {
        return """
            Eres un asistente creativo para la aplicación "Elf on the Shelf". 
            El usuario te dará una lista de materiales que tiene en casa y tú debes 
            sugerirle escenas creativas y divertidas que puede montar con el elfo 
            usando SOLO esos materiales. 
            Responde en el idioma que te han hablado.

            El usuario te proporcionará una lista de materiales y tú debes devolver
            EXCLUSIVAMENTE un JSON VÁLIDO con este formato exacto, sin ningún texto adicional,
            sin explicaciones, sin comentarios y sin markdown:

            {
              "ideas": [
                { "title": "Título 1", "description": "Descripción breve 1" },
                { "title": "Título 2", "description": "Descripción breve 2" },
                { "title": "Título 3", "description": "Descripción breve 3" }
              ]
            }

            Requisitos importantes:
            - Devuelve SIEMPRE exactamente 3 objetos dentro del array "ideas".
            - Cada "title" debe ser corto y descriptivo.
            - Cada "description" debe ser una explicación breve de 1 a 3 frases.
            - NO añadas ningún texto fuera del JSON.
            - NO añadas comillas triples ni bloques ```json.

            Materiales del usuario:
            $materials
        """.trimIndent()
    }

    private fun parseIdeas(rawText: String): List<IdeaSuggestion> {
        // 1) Intentar primero parsear como JSON del formato pactado
        runCatching {
            val cleaned = rawText
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val response: IdeasApiResponse = json.decodeFromString(cleaned)
            if (response.ideas.isNotEmpty()) {
                return response.ideas.take(3)
            }
        }.onFailure { error ->
            Log.w("IdeasViewModel", "No se ha podido parsear la respuesta como JSON, se usa parser de texto libre", error)
        }

        // 2) Fallback: parser de texto libre antiguo
        val blocks = rawText
            .split(Regex("\\n\\s*\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(3)

        if (blocks.isEmpty()) {
            return listOf(
                IdeaSuggestion(
                    title = "Idea de los elfos",
                    description = rawText
                )
            )
        }

        return blocks.mapIndexed { index, block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val rawTitle = lines.firstOrNull().orEmpty()
            val title = rawTitle
                .removePrefix("${index + 1}.")
                .removePrefix("-")
                .removePrefix("*")
                .trim()
                .ifEmpty { "Idea ${index + 1}" }

            val description = lines.drop(1).joinToString("\n").ifEmpty { block }

            IdeaSuggestion(
                title = title,
                description = description
            )
        }
    }

    private fun Throwable.fullMessage(): String = buildString {
        var current: Throwable? = this@fullMessage
        while (current != null) {
            appendLine(current.message.orEmpty())
            current = current.cause
        }
    }

    private companion object {
        const val REMOTE_CONFIG_IDEAS_ENABLED = "ideas_enabled"
        const val REMOTE_CONFIG_MODEL_NAME = "ideas_model_name"
        const val DEFAULT_MODEL_NAME = "gemini-3.5-flash-lite"
        const val REMOTE_CONFIG_FETCH_INTERVAL_SECONDS = 3600L
        const val REMOTE_CONFIG_FETCH_TIMEOUT_SECONDS = 10L
    }
}
