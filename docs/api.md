
# Sarthi Backend API Documentation

## Base URL

Local development:

`http://127.0.0.1:8000`

Android Emulator:

`http://10.0.2.2:8000`

## 1. Health Check

**Endpoint:** `GET /health`

Checks whether the backend is running.

### Successful Response

Status: `200 OK`

```json
{
  "status": "healthy",
  "project": "Sarthi"
}
```

## 2. Chat API

**Endpoint:** `POST /chat`

Accepts a user's message and returns Sarthi's response.

### Request Body

```json
{
  "message": "Hello Sarthi!",
  "conversation_id": null
}
```

### Request Fields

| Field | Type | Description |
|---|---|---|
| message | string | User's message. Required and cannot be empty. |
| conversation_id | string or null | Existing conversation ID, or null to start a new conversation. |

### Successful Response

Status: `200 OK`

```json
{
  "reply": "Hello! I'm Sarthi. How can I help you?",
  "conversation_id": "generated-uuid"
}
```

### Error Response

Status: `422 Unprocessable Entity`

Returned when the message is empty or contains only whitespace, or when the request body is invalid.

## 3. Conversation Handling

- A new conversation ID is generated when the client sends `null`.
- The client should reuse the returned ID for subsequent messages.
- If an unknown conversation ID is received, the backend starts a new conversation and returns a new ID.
- Conversations are currently stored in memory and are lost when the backend restarts.

## 4. Current Implementation Status

- FastAPI backend configured.
- Health check endpoint implemented.
- Chat endpoint implemented.
- Conversation ID generation and reuse implemented.
- Input validation implemented.
- Chat response is currently a placeholder.
- Actual AI integration is pending.

## 5. Android Integration Notes

- Android emulator should use `http://10.0.2.2:8000`.
- Android should send requests to `POST /chat`.
- Android should save and reuse the returned conversation ID.
- Android should handle network errors and HTTP validation errors.
- Internet permission and cleartext HTTP configuration may be required for local development.
