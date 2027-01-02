# spring-ai-rag-starter

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-21-blue.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-6db33f.svg)](https://spring.io/projects/spring-boot)
[![Next.js](https://img.shields.io/badge/Next.js-16.5.3-black.svg)](https://nextjs.org/)

Chat with your PDFs. Full-stack RAG starter with Spring AI, pgvector and Next.js. Run 100% local with Ollama, no API key needed, or plug in OpenAI/Groq. Answers with sources.

![Documents panel on the left with six ingested files, chat on the right with starter questions](docs/screenshots/frontend-documents.png)

## Features

- **Drag and drop upload**: PDF, TXT and MD files up to 10 MB, with progress and inline API errors.
- **Real ingestion pipeline**: Tika extracts the text, Spring AI splits it into chunks, embeddings land in pgvector.
- **Grounded answers**: each question retrieves the closest chunks and the model answers only from them.
- **Sources on every answer**: file name, chunk index and a text excerpt for each retrieved chunk.
- **Honest short-circuit**: when no chunk passes the similarity threshold the API returns `sources: []` instead of guessing.
- **Clean dark UI**: one page, documents on the left, chat on the right, stacked on mobile.
- **No CORS setup**: the browser only talks to Next.js, a rewrite proxies `/api` to the backend.
- **Two model profiles**: `ollama` (100% local, default) and `openai` (cloud).

## Architecture

```text
Browser (localhost:3000)
   |
   |  /api/*  (Next.js rewrite proxy, no CORS needed)
   v
Next.js frontend  (React 19, TypeScript, Tailwind)
   |
   |  plain HTTP to localhost:8080
   v
Spring Boot backend
   |-- POST /api/documents   Tika -> chunking -> embedding -> pgvector
   |-- GET  /api/documents   read the vector_store table
   '-- POST /api/chat        retrieve chunks -> chat model -> answer + sources
            |                                    |
            v                                    v
PostgreSQL 16 + pgvector (:55432)      Ollama (:11434) or OpenAI API
```

## Stack

| Layer | Choice |
|---|---|
| Backend | Java 21, Spring Boot 3.5.16, Spring AI 1.0.9, Maven |
| Frontend | Next.js 16.5.3, React 19.3.1, TypeScript, Tailwind CSS 4 |
| AI models | Ollama with `qwen3:4b-instruct` and `nomic-embed-text` by default, OpenAI (`gpt-4o-mini`, `text-embedding-3-small`) on request |
| Database | PostgreSQL 16 with the pgvector extension |

## Quickstart

Three steps: database, backend, frontend. Java 21, Node 20+ and Docker are required.

```bash
# 1. Database: PostgreSQL with pgvector on host port 55432
cp .env.example .env
docker compose up -d postgres

# 2. Backend. Pull the Ollama models once, set the variables, start.
ollama pull qwen3:4b-instruct
ollama pull nomic-embed-text
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:55432/ragdb
export SPRING_DATASOURCE_USERNAME=rag
export SPRING_DATASOURCE_PASSWORD=rag
export OLLAMA_CHAT_MODEL=qwen3:4b-instruct
export OLLAMA_EMBED_MODEL=nomic-embed-text
mvn -f backend/pom.xml spring-boot:run

# Health check, in a second terminal
curl http://localhost:8080/api/health
# {"status":"UP","project":"spring-ai-rag-starter"}

# 3. Frontend
cd frontend
npm install
npm run dev
# Open http://localhost:3000
```

Docker Compose reads `.env` directly, so step 1 puts PostgreSQL on port 55432
with the credentials the backend expects. The backend reads its variables from
the environment: export them as above, load the whole file with
`set -a; . ./.env; set +a`, or set them in your IDE run configuration. On
PowerShell use `$env:NAME = "value"` for the same names.

The rewrite target for `/api` defaults to `http://localhost:8080`. Override it
with `NEXT_PUBLIC_API_URL` or the server-side `API_URL`, see
`frontend/.env.example`.

## Profiles

`SPRING_PROFILES_ACTIVE` selects the model provider. The default is `ollama`.

| Profile | Provider | API key | Chat model | Embedding model | Dimensions |
|---|---|---|---|---|---|
| `ollama` (default) | local Ollama server | none | `qwen3:4b-instruct` | `nomic-embed-text` | 768 |
| `openai` | OpenAI cloud | `OPENAI_API_KEY` | `gpt-4o-mini` | `text-embedding-3-small` | 1536 |

```bash
# Run the backend against OpenAI instead of Ollama
export SPRING_PROFILES_ACTIVE=openai
export OPENAI_API_KEY=your-key-here
mvn -f backend/pom.xml spring-boot:run
```

Without `OLLAMA_CHAT_MODEL` the backend falls back to its built-in default
`qwen2.5:3b`.

A different embedding model usually means different vector dimensions. Switching
from `ollama` (768) to `openai` (1536) means the existing vectors no longer fit
the table, so drop it and re-ingest everything:

```bash
docker compose exec postgres psql -U rag -d ragdb -c "DROP TABLE IF EXISTS vector_store;"
```

The table is recreated on the next backend start.

## API

All routes live under `/api`. Errors always come back as `{"error":"..."}`.

| Method | Route | Purpose |
|---|---|---|
| GET | `/api/health` | Liveness check |
| POST | `/api/documents` | Upload a document (multipart field `file`) |
| GET | `/api/documents` | List ingested documents |
| POST | `/api/chat` | Ask a question (JSON body `{"question":"..."}`) |

```bash
# Upload: read with Tika, split into chunks, embedded and stored
curl -F "file=@./notes.txt" http://localhost:8080/api/documents
# {"source":"notes.txt","chunks":1,"status":"INGESTED"}

# List with chunk counts and last upload time
curl http://localhost:8080/api/documents
# [{"source":"notes.txt","chunks":1,"lastUploaded":"2026-07-12T09:30:00.000Z"}]

# Unsupported types, empty files and files without text are rejected
curl -F "file=@./photo.png" http://localhost:8080/api/documents
# HTTP 400 {"error":"Unsupported file type 'photo.png'. Supported types: pdf, txt, md."}
```

Every chunk is stored with three metadata fields: `source` (file name),
`chunkIndex` (0-based position) and `uploadedAt` (fixed-width UTC timestamp).

```bash
# Ask a question about the ingested documents
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{"question":"Which Spring Boot version does the backend use?"}'
```

A real response from a local run (Ollama `qwen3:4b-instruct`):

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
- When no chunk passes `RAG_SIMILARITY_THRESHOLD`, the model is not called at all:
  `{"answer":"The documents do not contain that information.","sources":[]}`
- A blank question is rejected: HTTP 400 `{"error":"Question must not be blank."}`

Retrieval is configured with environment variables:

| Variable                   | Default | Meaning                              |
|----------------------------|---------|--------------------------------------|
| `RAG_TOP_K`                | 4       | Maximum number of chunks per question |
| `RAG_SIMILARITY_THRESHOLD` | 0.5     | Minimum similarity score for a chunk  |

The frontend shows the same data in the chat panel: the question, the plain
text answer, and one card per source with the file name, chunk index and
excerpt.

![A real chat answer with four source cards showing file name, chunk index and excerpt](docs/screenshots/frontend-chat-sources.png)

## Tests

```bash
# Backend: unit and MVC tests, no Docker, no Ollama, no API key needed
mvn -f backend/pom.xml test

# Frontend: type check and production build
cd frontend
npm run build
```

## Known limits

- Re-ingesting a file does not deduplicate: the new chunks are stored next to
  the old ones. Drop `vector_store` and upload again for a clean slate.
- 10 MB per file, `pdf`, `txt` and `md` only.
- No authentication, this is meant for local development.
- The Groq cloud profile is not implemented yet.

## Roadmap

- [x] Step 1: Project scaffold (Spring Boot backend, Docker Compose, repo setup)
- [x] Step 2: PDF ingestion (chunking and embeddings into pgvector)
- [x] Step 3: Chat endpoint with retrieval and source citations
- [x] Step 4: Next.js chat frontend showing answers with sources
- [x] Step 5: Final polish (README, screenshots, run instructions)
- [ ] Groq cloud profile

## License

MIT, see [LICENSE](LICENSE).

## Author

Zayd Kassimi. Portfolio: [zaydkassimi.me](https://zaydkassimi.me).
