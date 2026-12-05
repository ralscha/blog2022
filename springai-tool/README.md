# Tool calling with Spring AI 2.1

Companion to [Tool/Function Calling with Spring AI](https://blog.rasc.ch/2025/01/spring-ai-tool.html). Use Java 25 or newer, set `OPENAI_API_KEY`, and optionally set `OPENAI_MODEL` to a compatible chat model that supports tools and temperature. The default is `gpt-4o-mini`.

```sh
./mvnw package
java -jar target/springaifunction-0.0.1.jar plain wiki
java -jar target/springaifunction-0.0.1.jar weather
```

On Windows use `mvnw.cmd`. Running the JAR with no arguments runs all three prompts. Wikipedia and Open-Meteo supply the external data. OpenAI calls use your account. Run the same weather prompt with the optional `weather-method` argument to use the reflection-based callback.
