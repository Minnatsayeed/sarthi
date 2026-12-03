package com.sarthi.app


data class UserPreferences(
    val preferred_language: String = "English",
    val explanation_level: String = "simple",
    val instruction_style: String = "step_by_step",
    val speech_speed: String = "normal"
)

data class UserPreferencesResponse(
    val user_id: String,
    val preferred_language: String,
    val explanation_level: String,
    val instruction_style: String,
    val speech_speed: String
)

data class UpdatePreferencesResponse(
    val message: String,
    val user_id: String,
    val preferred_language: String,
    val explanation_level: String,
    val instruction_style: String,
    val speech_speed: String
)