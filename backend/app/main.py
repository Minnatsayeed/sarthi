from fastapi import FastAPI

app = FastAPI(title="Sarthi Backend")

@app.get("/")
def home():
    return {"message": "Welcome to Sarthi!"}

@app.get("/health")
def health():
    return {"status": "healthy", "project": "Sarthi"}
