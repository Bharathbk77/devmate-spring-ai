# DevMate

An AI engineering assistant built with Java 21, Spring Boot 4.2 and Spring AI 2.1.

## Run locally

```bash
ollama serve               # in its own terminal
ollama pull qwen3:8b       # first time only
./mvnw spring-boot:run
```

Or run the app in Docker, with Ollama still on the host:

```bash
docker compose up --build
```

With Docker, open http://localhost:8080 for the web UI.

While changing the UI, keep the API on port 8080 and start the React dev server:

```bash
cd frontend
npm install                # first time only
npm run dev                # http://localhost:5173
```

## Try the API

```bash
curl localhost:8080/api/chat -H 'Content-Type: application/json' -d '{"message":"What is a Java record?"}'
curl -N localhost:8080/api/chat/stream -H 'Content-Type: application/json' -d '{"message":"Explain virtual threads"}'
curl localhost:8080/api/tickets/analyze -H 'Content-Type: application/json' -d '{"report":"Checkout returns 500 since the last release"}'
```

## Use Gemini instead

Copy `.env.example` to `.env`, set `AI_PROVIDER=google-genai` and `GEMINI_API_KEY`, then run `docker compose up`.

## Roadmap

- [x] 1. Chat API, streaming, switchable models
- [x] 2. Structured output
- [ ] 3. Conversations with the Session API
- [ ] 4. RAG with pgvector and citations
- [ ] 5. Tool calling with approval
- [ ] 6. MCP server and client
- [ ] 7. Agent patterns
- [ ] 8. Image and voice
- [ ] 9. Evaluation, guardrails and observability
