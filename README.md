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
- [ ] Step 2: PDF ingestion (chunking and embeddings into pgvector)
- [ ] Step 3: Chat endpoint with retrieval and source citations
- [ ] Step 4: Next.js chat frontend showing answers with sources
- [ ] Step 5: Ollama local profile and OpenAI/Groq cloud profiles

## Getting started (step 1)

```bash
# Start PostgreSQL with pgvector
docker compose up -d postgres

# Run the backend (Java 21 required)
mvn -f backend/pom.xml spring-boot:run

# Health check
curl http://localhost:8080/api/health
```

Copy `.env.example` to `.env` and adjust values as needed.

## License

MIT, see [LICENSE](LICENSE).
