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
- [ ] Step 3: Chat endpoint with retrieval and source citations
- [ ] Step 4: Next.js chat frontend showing answers with sources
- [ ] Step 5: Ollama local profile and OpenAI/Groq cloud profiles

## Getting started

```bash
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
