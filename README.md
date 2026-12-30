# spring-ai-rag-starter

Chat with your PDFs. Full-stack RAG starter with Spring AI, pgvector and Next.js. Run 100% local with Ollama, no API key needed, or plug in OpenAI/Groq. Answers with sources.

**Status:** work in progress, built step by step.

## Planned stack

- **Backend:** Spring Boot 3.5 (Java 21), Spring AI 1.0, Maven
- **Database:** PostgreSQL 16 with the pgvector extension
- **Frontend:** Next.js
- **Models:** Ollama for 100% local runs, or OpenAI / Groq in the cloud

## Roadmap

- [x] Step 1: Project scaffold (Spring Boot backend, Docker Compose, repo setup)
- [x] Step 2: PDF ingestion (chunking and embeddings into pgvector)
- [x] Step 3: Chat endpoint with retrieval and source citations
- [x] Step 4: Next.js chat frontend showing answers with sources
- [ ] Step 5: Ollama local profile and OpenAI/Groq cloud profiles

## Getting started

```bash
# Pull the models used by the local profile (first run only)
ollama pull qwen2.5:3b
ollama pull nomic-embed-text

# Start PostgreSQL with pgvector
docker compose up -d postgres

# Run the backend (Java 21 required). Defaults to the local ollama profile.
mvn -f backend/pom.xml spring-boot:run

# Health check
curl http://localhost:8080/api/health
```

Copy `.env.example` to `.env` and adjust values as needed. Docker Compose reads
`.env` directly; backend variables are read from the environment, so export them
in your shell or set them in your IDE run configuration.

If port 5432 is already taken on your machine (for example by another local
PostgreSQL), set `POSTGRES_PORT` in `.env` and point `SPRING_DATASOURCE_URL` at
the same port.

## Ingesting documents (step 2)

Supported types: `pdf`, `txt`, `md`, up to 10 MB per file. Empty files, unsupported
types and files without extractable text are rejected with HTTP 400.

```bash
# Upload a document: it is read with Tika, split into chunks, embedded and
# stored in the vector_store table
curl -F "file=@./notes.txt" http://localhost:8080/api/documents
# {"source":"notes.txt","chunks":1,"status":"INGESTED"}

# List ingested documents with chunk counts and last upload time
curl http://localhost:8080/api/documents
# [{"source":"notes.txt","chunks":1,"lastUploaded":"2026-07-12T09:30:00.000Z"}]

# Unsupported types are rejected with a clear error
curl -F "file=@./photo.png" http://localhost:8080/api/documents
# HTTP 400 {"error":"Unsupported file type 'photo.png'. Supported types: pdf, txt, md."}
```

Every chunk is stored with three metadata fields: `source` (file name),
`chunkIndex` (0-based position) and `uploadedAt` (fixed-width UTC timestamp).

## Chatting (step 3)

`POST /api/chat` retrieves the chunks closest to your question and asks the chat
model to answer only from them. The default chat model is `qwen2.5:3b`; set
`OLLAMA_CHAT_MODEL` to use another installed model without touching the config.

```bash
# Ask a question about the ingested documents
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{"question":"Which Spring Boot version does the backend use?"}'

# Blank and missing questions are rejected
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{"question":"   "}'
# HTTP 400 {"error":"Question must not be blank."}
```

A real response from a local run (Ollama `qwen3:4b-instruct`, `fact-check.txt`
and `sample-notes.txt` ingested):

```json
{
  "answer": "The spring-ai-rag-starter backend uses Spring Boot 3.5.16.",
  "sources": [
    {
      "source": "fact-check.txt",
      "chunkIndex": 0,
      "excerpt": "The spring-ai-rag-starter backend is built with Spring Boot 3.5.16 and Spring AI 1.0.9. It stores document chunks in pgvector and generates answers with a local Ollama chat model."
    },
    {
      "source": "sample-notes.txt",
      "chunkIndex": 0,
      "excerpt": "Spring AI RAG starter ingestion check. This small text file is uploaded to prove the full path works: Tika reads it, TokenTextSplitter chunks it, Ollama embeds the chunks with nomic-embed-text, and..."
    }
  ]
}
```

How it behaves:

- `sources` lists every retrieved chunk in retrieval order, nothing is deduplicated.
- `excerpt` is the chunk text collapsed to a single line and truncated at 200 characters.
- When no chunk passes `RAG_SIMILARITY_THRESHOLD`, the model is not called at all.
  The API answers with the honest short-circuit:
  `{"answer":"The documents do not contain that information.","sources":[]}`

Retrieval is configured with environment variables:

| Variable                 | Default | Meaning                              |
|--------------------------|---------|--------------------------------------|
| `RAG_TOP_K`              | 4       | Maximum number of chunks per question |
| `RAG_SIMILARITY_THRESHOLD` | 0.5   | Minimum similarity score for a chunk  |

## Frontend (step 4)

The Next.js frontend is a single page: documents on the left, chat on the right,
dark theme, stacked on mobile. The browser only talks to the Next.js origin;
a rewrite in `frontend/next.config.ts` proxies `/api` requests to the Spring Boot
backend, so the backend needs no CORS configuration.

```bash
# Full local run sequence, backend first
docker compose up -d postgres
mvn -f backend/pom.xml spring-boot:run

# Second terminal, frontend next
cd frontend
npm install
npm run dev
# Open http://localhost:3000
```

The rewrite target defaults to `http://localhost:8080`. Override it with
`NEXT_PUBLIC_API_URL` or the server-side `API_URL`, see `frontend/.env.example`.

In the browser: drop a PDF, TXT, or MD file into the documents panel (up to
10 MB, progress and API errors are shown inline), then ask questions in the
chat panel. Every answer lists the source chunks it came from.

> Screenshot placeholder for step 6: replace this line with a screenshot of the
> chat page once screenshots exist.

## Switching the embedding provider

The profiles use different embedding models, and a different model usually means
different vector dimensions:

| Profile | Embedding model      | Dimensions |
|---------|----------------------|------------|
| ollama  | nomic-embed-text     | 768        |
| openai  | text-embedding-3-small | 1536     |

Switching the provider changes the vector dimensions (768 to 1536), so the
existing vectors no longer fit the table. Drop the vector table and re-ingest
everything:

```bash
docker compose exec postgres psql -U rag -d ragdb -c "DROP TABLE IF EXISTS vector_store;"
```

The table is recreated on the next backend start.

## Tests

```bash
mvn -f backend/pom.xml test
```

The test suite runs without Docker, without Ollama and without an API key.

## License

MIT, see [LICENSE](LICENSE).
