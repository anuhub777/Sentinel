from fastapi import FastAPI
from pydantic import BaseModel
import psutil
from sentence_transformers import SentenceTransformer, util
import time
import numpy as np
import uuid

app = FastAPI(title="Sentinel ML Service")

# Load lightweight embedding model for semantic caching
print("Loading SentenceTransformer model...")
# all-MiniLM-L6-v2 is fast and small (~80MB)
embedder = SentenceTransformer('all-MiniLM-L6-v2')
print("Model loaded.")

# In-memory semantic cache
# Structure: [{"id": str, "embedding": array, "prompt": str, "response": str, "timestamp": float}]
semantic_cache = []
SIMILARITY_THRESHOLD = 0.85

class BotRequest(BaseModel):
    client_id: str
    interval_ms: float
    endpoint: str

class BotResponse(BaseModel):
    is_bot: bool
    bot_score: float
    penalty_multiplier: float
    reason: str

class SemanticRequest(BaseModel):
    prompt: str

class SemanticResponse(BaseModel):
    cache_hit: bool
    response: str
    similarity_score: float

class MetricsResponse(BaseModel):
    cpu_usage: float
    multiplier: float

@app.post("/analyze-bot", response_model=BotResponse)
def analyze_bot(req: BotRequest):
    """
    Analyzes traffic features to detect bots.
    If interval is unnaturally consistent or too fast, flag as bot.
    """
    bot_score = 0.0
    reason = "Normal traffic"

    if req.interval_ms < 50:
        bot_score += 0.8
        reason = "Extremely rapid requests (< 50ms)"
    elif req.interval_ms < 200:
        bot_score += 0.5
        reason = "Fast automated requests (< 200ms)"

    is_bot = bot_score >= 0.7
    
    # If bot, severely restrict rate limit (e.g., multiply base limit by 0.1)
    penalty = 0.1 if is_bot else (0.5 if bot_score >= 0.4 else 1.0)
    
    return BotResponse(
        is_bot=is_bot,
        bot_score=bot_score,
        penalty_multiplier=penalty,
        reason=reason
    )

@app.post("/semantic-cache", response_model=SemanticResponse)
def check_semantic_cache(req: SemanticRequest):
    """
    Checks if a semantically similar prompt exists in cache.
    If yes, return cached response to save LLM tokens.
    """
    query_embedding = embedder.encode(req.prompt, convert_to_tensor=True)

    best_score = 0.0
    best_match = None

    if semantic_cache:
        # Extract all cache embeddings
        cache_embeddings = np.array([item["embedding"] for item in semantic_cache])
        # Compute cosine similarity
        cos_scores = util.cos_sim(query_embedding, cache_embeddings)[0]
        
        # Find best match
        best_idx = np.argmax(cos_scores).item()
        best_score = cos_scores[best_idx].item()
        
        if best_score >= SIMILARITY_THRESHOLD:
            best_match = semantic_cache[best_idx]

    if best_match:
        return SemanticResponse(
            cache_hit=True,
            response=best_match["response"],
            similarity_score=best_score
        )
    
    # If cache miss, simulate an LLM generation (for demo purposes)
    simulated_response = f"Generated response for: {req.prompt}"
    
    # Add to cache
    semantic_cache.append({
        "id": str(uuid.uuid4()),
        "embedding": query_embedding.cpu().numpy(),
        "prompt": req.prompt,
        "response": simulated_response,
        "timestamp": time.time()
    })
    
    # Keep cache small for demo
    if len(semantic_cache) > 100:
        semantic_cache.pop(0)

    return SemanticResponse(
        cache_hit=False,
        response=simulated_response,
        similarity_score=best_score
    )

@app.get("/metrics-multiplier", response_model=MetricsResponse)
def get_metrics():
    """
    Dynamically adjusts rate limits based on server CPU load.
    High load -> lower limits to protect the server.
    """
    cpu_percent = psutil.cpu_percent(interval=0.1)
    
    multiplier = 1.0
    if cpu_percent > 80:
        multiplier = 0.3  # Severe stress, cut limits by 70%
    elif cpu_percent > 50:
        multiplier = 0.6  # Moderate stress, cut limits by 40%

    return MetricsResponse(
        cpu_usage=cpu_percent,
        multiplier=multiplier
    )

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)
