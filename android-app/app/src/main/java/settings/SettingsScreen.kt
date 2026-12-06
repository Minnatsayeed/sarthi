
package com.sarthi.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.sarthi.app.ChatRepository
import com.sarthi.app.getOrCreateUserId
import com.sarthi.app.UserPreferences
import kotlinx.coroutines.launch
import retrofit2.HttpException

private val SettingsBackground = Color(0xFFF3EEFC)
private val SettingsPurple = Color(0xFF8062B0)
private val SettingsText = Color(0xFF30263B)
private val SettingsSecondary = Color(0xFF82778C)
private val SettingsBorder = Color(0xFFE5D9F1)
private val SettingsSelected = Color(0xFFE6D8FA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {

    val context = LocalContext.current
    val userId = remember { getOrCreateUserId(context) }
    val repository = remember { ChatRepository() }
    val scope = rememberCoroutineScope()

    var language by remember { mutableStateOf("English") }
    var explanation by remember { mutableStateOf("Simple") }
    var instruction by remember { mutableStateOf("Step-by-step") }
    var speechSpeed by remember { mutableStateOf("Normal") }

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }

    LaunchedEffect(userId) {
        try {
            val preferences = repository.getUserPreferences(userId)

            language = preferences.preferred_language
            explanation = preferences.explanation_level.replaceFirstChar {
                it.uppercase()
            }
            instruction = if (
                preferences.instruction_style == "step_by_step"
            ) {
                "Step-by-step"
            } else {
                "Normal"
            }
            speechSpeed = preferences.speech_speed.replaceFirstChar {
                it.uppercase()
            }

        } catch (e: Exception) {

            if (e is HttpException && e.code() == 404) {
                try {
                    repository.updateUserPreferences(
                        userId,
                        UserPreferences()
                    )

                    val preferences =
                        repository.getUserPreferences(userId)

                    language = preferences.preferred_language
                    explanation = preferences.explanation_level.replaceFirstChar {
                        it.uppercase()
                    }
                    instruction = if (
                        preferences.instruction_style == "step_by_step"
                    ) {
                        "Step-by-step"
                    } else {
                        "Normal"
                    }
                    speechSpeed = preferences.speech_speed.replaceFirstChar {
                        it.uppercase()
                    }

                } catch (error: Exception) {
                    statusMessage = "Could not load preferences."
                }
            } else {
                statusMessage = "Could not load preferences."
            }

        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        Text(
            text = "Settings",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = SettingsText
        )

        Text(
            text = "Make Sarathi feel right for you",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = SettingsSecondary
        )

        if (isLoading) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    color = SettingsPurple
                )
            }

        } else {

            PreferenceCard(title = "Preferred Language") {
                PreferenceOptions(
                    options = listOf("English", "Hindi", "Bengali"),
                    selectedOption = language,
                    onOptionSelected = { language = it }
                )
            }

            PreferenceCard(title = "Explanation Level") {
                PreferenceOptions(
                    options = listOf("Simple", "Detailed"),
                    selectedOption = explanation,
                    onOptionSelected = { explanation = it }
                )
            }

            PreferenceCard(title = "Instruction Style") {
                PreferenceOptions(
                    options = listOf("Step-by-step", "Normal"),
                    selectedOption = instruction,
                    onOptionSelected = { instruction = it }
                )
            }

            PreferenceCard(title = "Speech Speed") {
                PreferenceOptions(
                    options = listOf("Slow", "Normal", "Fast"),
                    selectedOption = speechSpeed,
                    onOptionSelected = { speechSpeed = it }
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
                                    instruction_style =
                                        if (instruction == "Step-by-step") {
                                            "step_by_step"
                                        } else {
                                            "normal"
                                        },
                                    speech_speed = speechSpeed.lowercase()
                                )
                            )

                            statusMessage =
                                "Preferences saved successfully!"

                        } catch (e: Exception) {
                            statusMessage =
                                "Could not save preferences: ${e.message}"
                        } finally {
                            isSaving = false
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SettingsPurple,
                    contentColor = Color.White
                )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Save Preferences",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (statusMessage.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White
                ) {
                    Text(
                        text = statusMessage,
                        modifier = Modifier.padding(16.dp),
                        color = SettingsText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferenceCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SettingsText,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start
            )

            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreferenceOptions(
    options: List<String>,
    selectedOption: String,
    onOptionSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { option ->

            val isSelected = option == selectedOption

            FilterChip(
                modifier = Modifier.weight(1f),
                selected = isSelected,
                onClick = {
                    onOptionSelected(option)
                },
                label = {
                    Text(
                        text = option,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SettingsSelected,
                    selectedLabelColor = SettingsPurple,
                    containerColor = Color.White,
                    labelColor = SettingsSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = SettingsBorder,
                    selectedBorderColor = SettingsPurple
                )
            )
        }
    }
}
