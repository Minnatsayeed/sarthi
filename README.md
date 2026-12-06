# Sarthi

**Technology, made human.**

Sarthi is a multilingual AI-powered smartphone companion designed to help elderly and digitally inexperienced people use smartphones independently.

## Core Features

- Live Screen Sharing and Guidance
- Smart Reminders
- Voice and Preference Adaptation
- Phone Calls and Text Messages

## Technology Stack

- Kotlin
- Jetpack Compose
- Python
- FastAPI
- Gemini Live API
- WebSocket

## Project Structure

- `android-app/` � Android application
- `backend/` � Python backend
- `docs/` � Project documentation

## Project Status

Phase 1: Foundation and setup.


## Phase 1 – Completion Status

Phase 1 focuses on establishing the basic Android application,
Python backend, and communication between them.

### Completed Tasks

- Created the initial Android application using Kotlin and Jetpack Compose.
- Set up the Python backend using FastAPI.
- Configured the backend to run using Uvicorn.
- Created basic backend API endpoints.
- Established the initial Android-to-backend communication.
- Created the shared GitHub repository.
- Added project documentation and setup instructions.

### Technology Stack

- Android: Kotlin, Jetpack Compose
- Backend: Python, FastAPI
- Server: Uvicorn
- Version Control: Git and GitHub


## API Documentation

### Base URL

For Android Emulator:
http://10.0.2.2:8000

For a Physical Android Device:
`http://YOUR_COMPUTER_LAN_IP:8000`

### Available Endpoints

#### 1. Welcome Endpoint

- Method: GET
- Route: /
- Description: Checks whether the backend server is responding.

Response:

{
  "message": "Welcome to Sarthi!"
}

#### 2. Health Check Endpoint

- Method: GET
- Route: /health
- Description: Checks the health status of the backend.

Response:

{
  "status": "healthy",
  "project": "Sarthi"
}

### API Communication

- Backend framework: FastAPI
- Data format: JSON
- HTTP method currently supported: GET
- Default backend port: 8000


## Known Limitations

The current Phase 1 version is an initial prototype.

The following features are not yet implemented:

1. AI-powered voice understanding and conversation.
2. Integration with external AI models.
3. Automated smartphone task execution.
4. Medicine reminder functionality.
5. Online shopping and cab booking assistance.
6. Financial task assistance.
7. Screen-sharing and advanced accessibility features.



## Current Implementation Status
- Backend integration completed.
- AI-powered text conversation integrated.
- English, Hindi, and Bengali language support tested successfully.
- Basic multilingual text interaction working.
- Further testing and improvements are required.

These features will be implemented in future development phases.



## Phase 3 – Voice Integration

### Testing
- Voice input and output tested.
- English, Hindi and Bengali language support tested.
- Microphone permissions and speech recognition errors checked.

### Status
Phase 3 testing completed.


## Phase 4 – Smart Reminders

### Features
- Create, edit, delete and complete reminders
- Natural-language reminder requests
- English and Hindi language support
- Date and time clarification
- Android notification support
- Reminder persistence

### Known Limitations
- Bengali reminder requests are not understood correctly.
- Bengali language support requires further improvement.

### Testing
- Phase 4 testing completed
- Reminder functionality and language handling tested
- Bengali language issue documented for future improvement



## Phase 5 – Screen-Sharing Guidance

### Features
- Screen-sharing permission using Android MediaProjection
- Screen capture and backend image processing
- Gemini-powered screen understanding
- Identification of buttons, menus and UI elements
- Simple step-by-step user guidance
- Multilingual guidance in English, Hindi and Bengali
- User-controlled screen-sharing sessions

### Testing
- Phase 5 testing completed
- Screen-sharing permissions and capture tested
- Screen understanding and guidance flow tested
- Error handling and session termination tested
- Testing report and checklist maintained

### Known Limitations
- Screen understanding may be inaccurate for complex or unexpected UI layouts.
- Guidance accuracy may vary depending on screen content and language.




## Phase 6 – Smart Calls & Messaging

### Features
- AI-powered call and message intent detection
- Recipient and message-content extraction
- English, Hindi and Bengali language support
- Contact selection and ambiguity handling
- Clarification workflow for incomplete requests
- Confirmation UI before executing calls or sending messages
- Call and SMS execution through Android
- Action handling and backend validation

### Safety
- Calls and messages require explicit user confirmation.
- Users can review the recipient and message before approval.
- Actions can be cancelled before execution.

### Testing
- Phase 6 testing completed
- API and endpoint functionality tested
- Multilingual and ambiguous recipient scenarios tested
- Confirmation, cancellation and failure handling tested
- End-to-end integration tested


# Phase 7: Final Documentation and Submission Preparation

## Objective
To prepare complete and accurate project documentation for the final submission of Sarathi.

## Tasks Completed

### 1. README.md
- Reviewed and updated the project overview.
- Documented the problem statement, objectives and key features.
- Included installation and setup instructions.
- Updated project limitations and future scope.

### 2. System Architecture
- Documented the Android application and FastAPI backend.
- Explained Gemini AI integration.
- Described database and connected services.
- Added the overall system workflow.

### 3. API Documentation
- Documented the main API endpoints.
- Included endpoint purposes and request/response formats.
- Added relevant API examples.

### 4. Technology Stack
- Listed programming languages, frameworks and libraries.
- Documented AI services and development tools.

### 5. Testing Documentation
- Summarised testing across development phases.
- Recorded test scenarios and results.
- Identified remaining issues and limitations.

### 6. Screenshots and Demo
- Organised application screenshots.
- Added the project demonstration video link.

### 7. Limitations and Future Scope
- Documented current limitations.
- Listed planned improvements.
- Included future voice and multilingual enhancements.

## Status
Final documentation and submission preparation are in progress.

## Conclusion
Phase 7 focuses on organising the project's technical documentation, testing results and demonstration materials to ensure Sarathi is ready for final submission.