# DevMate

An AI engineering assistant built with Java 21, Spring Boot 4.2 and Spring AI 2.1.

## Run locally

```bash
ollama serve               # in its own terminal
ollama pull qwen3:8b       # first time only
ollama pull nomic-embed-text  # first time only, for document search
ollama pull qwen3-vl:8b    # first time only, for questions about images (6 GB)
docker compose up -d db    # PostgreSQL
export APP_PASSWORD='choose-a-password'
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

## Login

One username and password protect the UI, the API and `/mcp`. Your browser asks for them.

- `APP_USERNAME`: `devmate` by default.
- `APP_PASSWORD`: always set a long, random one on a server. If it is empty, a new password is created at each start and written to the log.

Only `/actuator/health` works without a login. Use HTTPS on a server, because the password is sent with each request.

## Guardrails

- **Wrong passwords:** after 10 from one address, that address is blocked for up to 15 minutes. Restarting the app clears the block.
- **AI requests:** 20 per minute for the whole app. Change it with `AI_REQUESTS_PER_MINUTE`. A code review counts as one request but makes several model calls. `/mcp` is not included.
- **Prompt injection:** documents and tool results are marked as data, and the model is told not to follow instructions inside them. This lowers the risk but does not remove it.
- **Approval:** sending an email or deleting a document always needs a click on Approve. The full email is shown first, so read it before approving.

## Check the quality of the answers

The normal tests use a fake model. After changing a prompt or a model, check the real answers. Ollama must be running, and it takes a few minutes:

```bash
./mvnw test -Peval
```

It checks document answers, prompt injection, memory, email approval, bug severity and code review. A model can answer differently each time, so run a failed check again before changing anything. To try another model, put `OLLAMA_MODEL=...` in front of the command.

## See what the AI does

DevMate measures each request: how long every step took, which tools ran and how many tokens were used. The text of questions and answers is not recorded.

Numbers since the last start, without any extra software:

```bash
curl -u devmate localhost:8080/actuator/metrics                             # all names
curl -u devmate localhost:8080/actuator/metrics/gen_ai.client.token.usage   # tokens
curl -u devmate localhost:8080/actuator/metrics/gen_ai.client.operation     # model calls and their time
curl -u devmate localhost:8080/actuator/metrics/spring.ai.tool              # tool calls
curl -u devmate localhost:8080/actuator/metrics/devmate.agent               # code review agents
```

A name appears after its first use. Add `?tag=gen_ai.token.type:output` to the token address to count only the answers.

To see each request as a timeline, start Grafana (about 1 GB to download the first time) and then DevMate:

```bash
docker compose up -d grafana
TELEMETRY_ENABLED=true ./mvnw spring-boot:run
```

Ask something, open http://localhost:3000, and choose **Explore**, then **Tempo**, then **Search**. A code review shows the two reviewers side by side, followed by the fixer and the checker. Each log line also has the trace id of its request, so you can search for it in Tempo. Stopping Grafana with `docker compose rm -sf grafana` deletes its data.

## Try the API

`curl` asks for the password.

```bash
curl -u devmate localhost:8080/api/chat -H 'Content-Type: application/json' -d '{"conversationId":"7b0c1f8e-2f4a-4c1b-9d53-0a6f5f0f2a11","message":"What is a Java record?"}'
curl -u devmate -N localhost:8080/api/chat/stream -H 'Content-Type: application/json' -d '{"conversationId":"7b0c1f8e-2f4a-4c1b-9d53-0a6f5f0f2a11","message":"Show me an example of one"}'
curl -u devmate localhost:8080/api/chat/7b0c1f8e-2f4a-4c1b-9d53-0a6f5f0f2a11            # read the conversation
curl -u devmate -X DELETE localhost:8080/api/chat/7b0c1f8e-2f4a-4c1b-9d53-0a6f5f0f2a11  # delete it
curl -u devmate localhost:8080/api/tickets/analyze -H 'Content-Type: application/json' -d '{"report":"Checkout returns 500 since the last release"}'
```

Use the same `conversationId` (any UUID) to continue a conversation, and a new one to start fresh.

## Ask about your own documents

```bash
curl -u devmate localhost:8080/api/docs/upload -F 'file=@leave-policy.pdf'   # PDF, Word, Markdown, text...
curl -u devmate localhost:8080/api/docs                                      # list documents
curl -u devmate -X DELETE localhost:8080/api/docs/leave-policy.pdf           # delete one
```

Answers that use a document name it under `citations`. Ollama and Gemini embeddings are not compatible, so upload the documents again after switching provider.

## Connect other AI apps with MCP

DevMate is an MCP server at `http://localhost:8080/mcp`. It offers three read-only tools: `get_current_time`, `list_documents` and `search_documents`. For example, in Claude Code:

```bash
claude mcp add --transport http devmate http://localhost:8080/mcp \
  --header "Authorization: Basic $(printf 'devmate:%s' "$APP_PASSWORD" | base64)"
```

Set `MCP_SERVER_ENABLED=false` to turn it off.

DevMate is also an MCP client, so its chat can use the tools of another MCP server:

```bash
MCP_CLIENT_ENABLED=true MCP_SERVER_URL=http://localhost:8081 ./mvnw spring-boot:run
```

Only tools that the other server marks as read-only are used. Connect only to servers you trust. Servers that need a login, including another DevMate, are not supported yet.

## Use Gmail

Set `GMAIL_USERNAME` and `GMAIL_APP_PASSWORD` as environment variables before starting the app. Never write them in a file that is committed. Anyone with the DevMate login can then read your mail through the chat.

## Review code with agents

```bash
curl -u devmate localhost:8080/api/reviews -H 'Content-Type: application/json' -d '{"code":"String n = null; return n.length();"}'
```

Or open the Code review page in the web UI. Two agent patterns work together:

1. **Parallelization:** a bug reviewer and a security reviewer read the code at the same time.
2. **Evaluator-optimizer:** a fixer corrects the code and a checker approves it or sends it back, for at most two attempts.

One review usually needs 2 to 6 model calls, so it can take a few minutes with a local model. The code is never run.

## Images and voice

Ask about a screenshot on the Image page, or with:

```bash
curl -u devmate localhost:8080/api/images/ask -F 'image=@error.png' -F 'question=What does this error mean?'
```

PNG, JPEG and WebP files up to 5 MB work. DevMate does not store the image. With Gemini, it is sent to Google.

In the chat, **Speak** turns speech into text and **Read aloud** reads an answer. Both are browser features, so they do not use the AI model. Some browsers, such as Chrome, send the recording to their own speech service. Speak is hidden in browsers that do not support it.

## Where data is stored

Conversations and documents are stored in PostgreSQL with the pgvector extension.

- Locally: the `db` service in `compose.yaml`. `docker compose down -v` deletes the data.
- Anywhere else: set `SPRING_DATASOURCE_URL` (starting with `jdbc:postgresql://`), `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`.

## Use Gemini instead

Copy `.env.example` to `.env`, set `AI_PROVIDER=google-genai` and `GEMINI_API_KEY`, then run `docker compose up`.

## Roadmap

- [x] 1. Chat API, streaming, switchable models
- [x] 2. Structured output
- [x] 3. Conversations with the Session API
- [x] 4. RAG with pgvector and citations
- [x] 5. Tool calling with approval
- [x] 6. MCP server and client
- [x] 7. Agent patterns
- [x] 8. Image and voice
- [x] 9. Evaluation, guardrails and observability
