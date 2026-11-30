
from fastapi import FastAPI
from pydantic import BaseModel
from uuid import uuid4

app = FastAPI(title="Sarthi Backend")


# Temporary storage for conversations
conversations = {}


# Structure of incoming chat requests
class ChatRequest(BaseModel):
    message: str
    conversation_id: str | None = None


@app.get("/")
def home():
    return {"message": "Welcome to Sarthi!"}


@app.get("/health")
def health():
    return {"status": "healthy", "project": "Sarthi"}


@app.post("/chat")
def chat(request: ChatRequest):

    # Generate a new ID for a new conversation
    if request.conversation_id is None:
        conversation_id = str(uuid4())
        conversations[conversation_id] = []
    else:
        conversation_id = request.conversation_id

    # Temporary placeholder reply
    reply = "Hello! I'm Sarthi. How can I help you?"

    # Save the conversation message
    conversations[conversation_id].append({
        "user": request.message,
        "assistant": reply
    })

    # Return the response
    return {
        "reply": reply,
        "conversation_id": conversation_id
    }
