# RAG with Spring AI 2.1

Companion to [RAG with Spring AI](https://blog.rasc.ch/2025/07/spring-ai-rag.html). Use Java 25 or newer, Docker Compose, and a running Ollama server.

```sh
docker compose up -d
ollama pull bge-m3:567m
ollama pull gemma3n:e4b
./mvnw package
java -jar target/ragdemo-0.0.1.jar index https://www.ipcc.ch/site/assets/uploads/2025/01/2407_CDR_CCUS_Report.pdf
java -jar target/ragdemo-0.0.1.jar ask basic "What does the report say about carbon dioxide removal?"
```

On Windows use `mvnw.cmd`. You can index a local PDF path, including a quoted path with spaces. Indexing the same source again replaces its chunks in one transaction. The demo only manages chunks tagged with its own `report_source` metadata. Use a fresh database for a clean comparison with older versions.

The four query modes are `basic`, `filtered`, `rewrite`, and `expand`. With no arguments the application indexes the full sample collection and runs all four modes.
