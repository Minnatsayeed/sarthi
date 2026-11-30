# Sarthi — Project Instructions

## Project Overview
Sarthi is a multilingual AI smartphone companion designed to help elderly and digitally inexperienced users use smartphones independently.

Tagline: Technology, made human.

## Core Features
1. Live screen sharing and step-by-step guidance.
2. Smart reminders.
3. Adaptive voice and user preferences.
4. Phone calls and text messages.

## Technology Stack
- Android: Kotlin and Jetpack Compose.
- Backend: Python and FastAPI.
- AI: Gemini Live API.
- Communication: WebSocket.
- Local preferences: Android DataStore.

## Development Rules
- Keep Android and backend code in their respective folders.
- Never commit API keys, passwords, or secrets.
- Ask for user confirmation before calls and messages.
- Never implement hidden screen or microphone capture.
- The user must remain in control of phone actions.
- Keep code modular and readable.
- Test changes before merging into main.
