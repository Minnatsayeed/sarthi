package com.sarthi.app.ui.settings

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import com.sarthi.app.ChatRepository
import com.sarthi.app.UserPreferences
import com.sarthi.app.getOrCreateUserId
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {

    var language by remember { mutableStateOf("English") }
    var explanation by remember { mutableStateOf("Simple") }
    var instruction by remember { mutableStateOf("Step-by-step") }
    var speechSpeed by remember { mutableStateOf("Normal") }
    val context = LocalContext.current
    val userId = getOrCreateUserId(context)
    val repository = remember { ChatRepository() }
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    LaunchedEffect(userId) {
        isLoading = true
        statusMessage = ""

        try {
            val preferences = try {
                repository.getUserPreferences(userId)
            } catch (e: retrofit2.HttpException) {
                if (e.code() == 404) {
                    repository.updateUserPreferences(
                        userId,
                        UserPreferences()
                    )

                    repository.getUserPreferences(userId)
                } else {
                    throw e
                }
            }

            language = preferences.preferred_language

            explanation = preferences.explanation_level
                .replaceFirstChar { it.uppercase() }

            instruction = if (preferences.instruction_style == "step_by_step") {
                "Step-by-step"
            } else {
                "Normal"
            }

            speechSpeed = preferences.speech_speed
                .replaceFirstChar { it.uppercase() }
        } catch (e: Exception) {
            statusMessage = "Could not load preferences: ${e.message}"
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {

        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge
        )

        Text(
            text = "Preferred Language",
            style = MaterialTheme.typography.titleLarge
        )

        Row {
            listOf("English", "Hindi", "Bengali").forEach {
                FilterChip(
                    selected = language == it,
                    onClick = { language = it },
                    label = {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    modifier = Modifier.padding(vertical = 4.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Color.DarkGray,
                        selectedLabelColor = Color(0xFF2E7D32)
                    )
                )
            }
        }

        Text(
            text = "Explanation Level",
            style = MaterialTheme.typography.titleLarge
        )

        Row {
            listOf("Simple", "Detailed").forEach {
                FilterChip(
                    selected = explanation == it,
                    onClick = { explanation = it },
                    label = {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    modifier = Modifier.padding(vertical = 4.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Color.DarkGray,
                        selectedLabelColor = Color(0xFF2E7D32)
                    )
                )
            }
        }

        Text(
            text = "Instruction Style",
            style = MaterialTheme.typography.titleLarge
        )

        Row {
            listOf("Step-by-step", "Normal").forEach {
                FilterChip(
                    selected = instruction == it,
                    onClick = { instruction = it },
                    label = {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    modifier = Modifier.padding(vertical = 4.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Color.DarkGray,
                        selectedLabelColor = Color(0xFF2E7D32)
                    )
                )
            }
        }

        Text(
            text = "Speech Speed",
            style = MaterialTheme.typography.titleLarge
        )

        Row {
            listOf("Slow", "Normal", "Fast").forEach {
                FilterChip(
                    selected = speechSpeed == it,
                    onClick = { speechSpeed = it },
                    label = {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    modifier = Modifier.padding(vertical = 4.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Color.DarkGray,
                        selectedLabelColor = Color(0xFF2E7D32)
                    )
                )
            }
        }
        if (isLoading) {
            CircularProgressIndicator()
        }

        if (statusMessage.isNotEmpty()) {
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        Button(
            onClick = {
                scope.launch {
                    isSaving = true
                    statusMessage = ""

                    try {
                        repository.updateUserPreferences(
                            userId,
                            UserPreferences(
                                preferred_language = language,
                                explanation_level = explanation.lowercase(),
                                instruction_style = if (instruction == "Step-by-step") {
                                    "step_by_step"
                                } else {
                                    "normal"
                                },
                                speech_speed = speechSpeed.lowercase()
                            )
                        )

                        statusMessage = "Preferences saved successfully!"

                    } catch (e: Exception) {
                        statusMessage = "Failed to save: ${e.message}\n${(e as? retrofit2.HttpException)?.response()?.errorBody()?.string()}"
                    } finally {
                        isSaving = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            enabled = !isSaving && !isLoading
        ) {
            Text(if (isSaving) "Saving..." else "Save Preferences")
        }

    }
}