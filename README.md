# 🛡️ Sentinel — Intelligent ML-Powered API Gateway

> A distributed, Redis-backed rate limiting gateway enhanced with real-time Machine Learning for bot detection, semantic caching, and adaptive traffic management.

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green?logo=springboot)
![Python](https://img.shields.io/badge/Python-FastAPI-blue?logo=python)
![Redis](https://img.shields.io/badge/Redis-Alpine-red?logo=redis)
![Grafana](https://img.shields.io/badge/Grafana-Prometheus-yellow?logo=grafana)

---

## 📌 Problem Statement

In modern cloud infrastructure, APIs are constantly exposed to malicious bot attacks, DDoS attempts, and abusive traffic spikes. Traditional rate limiters rely on **static, hardcoded thresholds** (e.g., "100 requests per minute") which are fundamentally flawed:

- They **blindly block legitimate users** during expected high-traffic events (flash sales, product launches).
- They **fail to stop sophisticated bots** that deliberately space requests just below the threshold.
- With the rise of **expensive Generative AI APIs** (ChatGPT, Claude), repeated or semantically identical queries can silently exhaust token budgets worth hundreds of dollars.

---

## 💡 Proposed Solution

**Sentinel** moves beyond static rules by integrating a real-time **Python ML sidecar** with a robust **Java Spring Boot** core. The system makes intelligent, context-aware decisions on every single request.

### Architecture

```
                    Client Request
                          │
                    ┌─────▼─────┐
                    │  Spring   │
                    │  Boot     │◄──── /check endpoint
                    │  Gateway  │
                    └─────┬─────┘
                          │
              ┌───────────▼───────────┐
              │  RateLimiterService   │
              │  (Dynamic Limits)     │
              │                       │
              │  effectiveLimit =     │
              │  baseLimit × MLMulti  │
              └───────┬───────┬───────┘
                      │       │
          ┌───────────▼──┐  ┌─▼──────────────┐
          │  Redis       │  │ Python ML      │
          │  (Atomic     │  │ Sidecar        │
          │   Storage)   │  │                │
          └──────────────┘  │ • Bot Detector │
                            │ • Semantic     │
                            │   Cache        │
                            │ • CPU Metrics  │
                            └────────────────┘
                                    │
                    ┌───────────────▼───────────────┐
                    │  Prometheus + Grafana         │
                    │  (Real-time Observability)    │
                    └──────────────────────────────┘
```

---

## ⚙️ Rate Limiting Algorithms

### Fixed Window
Divides time into rigid intervals and counts requests per window. Simple, fast, and memory-efficient — uses **one Redis key per client**.

### Token Bucket
Tokens are refilled at a steady rate. Each request costs one token. Allows **controlled bursts** while enforcing a long-term average rate. Used by **AWS API Gateway, Stripe, and Shopify** in production.

---

## 🧠 AI/ML Intelligence Layer

### 1. Bot Detection (`POST /analyze-bot`)
Analyzes the **time interval between consecutive requests** to identify non-human traffic patterns:

| Interval | Bot Score | Penalty |
|----------|-----------|---------|
| < 50ms (extremely rapid) | +0.8 | 0.1× (90% limit reduction) |
| < 200ms (automated) | +0.5 | 0.5× (50% limit reduction) |
| ≥ 200ms (normal) | 0.0 | 1.0× (no penalty) |

If the total bot score reaches **≥ 0.7**, the client is classified as a bot and their rate limit is slashed to just 10% of normal capacity.

### 2. Semantic Caching (`POST /semantic-cache`)
Prevents redundant expensive LLM API calls by detecting **semantically identical questions** — even when worded differently.

**How it works:**
1. Incoming text is converted to a **384-dimensional embedding vector** using `SentenceTransformer` (`all-MiniLM-L6-v2`).
2. The vector is compared against cached vectors using **cosine similarity**.
3. If similarity **≥ 0.85** → **Cache Hit** → Return cached response instantly (zero API cost).
4. If similarity **< 0.85** → **Cache Miss** → Generate new response and cache it.

> Example: *"How do I reset my password?"* and *"What's the process to change my password?"* are recognized as the same query.

### 3. Adaptive Rate Limiting (`GET /metrics-multiplier`)
Dynamically adjusts rate limits based on real-time **server CPU load**:

| CPU Usage | Multiplier | Effect |
|-----------|-----------|--------|
| 0% – 50% | 1.0× | Full rate limit (normal) |
| 51% – 80% | 0.6× | 40% reduction (moderate stress) |
| 81% – 100% | 0.3× | 70% reduction (severe stress) |

The system **never drops the effective limit below 1 request/min**, ensuring clients are never permanently locked out.

---

## 🏗️ Tech Stack

| Component | Technology | Purpose |
|-----------|-----------|---------|
| **Core Gateway** | Java 21, Spring Boot 3.5 | Request handling, rate limit enforcement |
| **ML Engine** | Python, FastAPI, SentenceTransformers | Bot detection, semantic caching, metrics |
| **Data Store** | Redis | Distributed, atomic rate limit counters |
| **Monitoring** | Prometheus + Grafana | Real-time metrics and dark-mode dashboards |
| **Containerization** | Docker Compose | One-command deployment |
| **API Docs** | Swagger / OpenAPI | Interactive API documentation |

---

## 🚀 Getting Started

### Prerequisites
- Java 21+
- Python 3.9+
- Docker & Docker Compose
- Redis (or use Docker)

### 1. Start the Infrastructure (Redis + Prometheus + Grafana)
```bash
cd Sentinel
docker-compose up -d --build
```

### 2. Start the Python ML Service
```bash
cd ml-service
pip3 install -r requirements.txt
python3 main.py
```
The ML service starts on `http://localhost:8000`.

### 3. Start the Java Spring Boot Application
```bash
./mvnw spring-boot:run
```
The gateway starts on `http://localhost:8080`.

### 4. Run the Load Tester
```bash
# Normal traffic simulation
python3 simulator/load_tester.py --mode normal --threads 3

# Bot attack simulation (100 req/sec)
python3 simulator/load_tester.py --mode bot_attack --threads 5
```

### 5. View Grafana Dashboard
1. Open `http://localhost:3000` (login: `admin` / `admin`).
2. Go to **Dashboards → Import → Upload JSON** and select `dashboard.json`.
3. Watch allowed vs rejected requests in real-time!

---

## 📡 API Endpoints

### Rate Limiter
```
GET /check?clientId={id}&algorithm={fixed|token-bucket}
```
Returns `200 OK` if allowed, `429 Too Many Requests` if blocked.

**Response Headers:**
- `X-RateLimit-Limit` — Maximum allowed requests
- `X-RateLimit-Remaining` — Remaining requests in window
- `Retry-After` — Seconds until next allowed request

### Semantic Chat Cache
```
POST /api/chat
Content-Type: application/json

{ "prompt": "How do I reset my password?" }
```
Returns cached response if semantically similar query exists.

### API Documentation
```
http://localhost:8080/swagger-ui.html
```

---

## 🧪 Testing & Results

During load testing with the traffic simulator:

- ✅ **Bot Detection:** When simulated DDoS traffic was introduced (100 req/sec), the ML engine identified the anomalous interval patterns and throttled malicious clients within milliseconds, reducing their effective limit to just **1 request/min**.
- ✅ **Semantic Caching:** Successfully intercepted 100% of rephrased redundant queries, demonstrating significant potential for LLM API cost reduction.
- ✅ **Adaptive Limiting:** Under simulated CPU stress, the system automatically reduced rate limits by up to 70%, protecting backend servers from overload.
- ✅ **Fail-Open Resilience:** When the Python ML service was intentionally shut down, the Java gateway gracefully fell back to default static limits with zero downtime.

---

## 📁 Project Structure

```
Sentinel/
├── src/main/java/com/anubhav/ratelimiter/
│   ├── controller/
│   │   ├── RateLimiterController.java    # Main rate limit endpoint
│   │   └── ChatbotController.java        # Semantic cache demo
│   ├── service/
│   │   └── RateLimiterService.java       # Core logic + ML integration
│   ├── limiter/
│   │   ├── RateLimiter.java              # Interface
│   │   ├── FixedWindowRateLimiter.java   # Fixed Window algorithm
│   │   └── TokenBucketRateLimiter.java   # Token Bucket algorithm
│   ├── storage/
│   │   └── RedisRateLimitStorage.java    # Redis operations
│   └── config/
│       └── RateLimiterProperties.java    # Configuration
├── ml-service/
│   ├── main.py                           # FastAPI ML endpoints
│   └── requirements.txt
├── simulator/
│   └── load_tester.py                    # Traffic simulator
├── docker-compose.yml                    # Redis + Prometheus + Grafana
├── prometheus.yml                        # Prometheus scrape config
├── dashboard.json                        # Pre-built Grafana dashboard
└── pom.xml
```

---

## 👤 Author

**Anubhav Verma**

---

## 📄 License

This project is open-source and available under the [MIT License](LICENSE).
