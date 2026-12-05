package com.example.demo;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.tool.method.MethodToolCallback;
import org.springframework.ai.tool.support.ToolDefinitions;
import org.springframework.util.ReflectionUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.client.RestClient;

@SpringBootApplication
public class DemoApplication implements ApplicationRunner {
  private static final String TENNIS = "Who won the 2025 men's Barcelona Open?";

  private final ChatClient chat;
  private final WikipediaArticleFetcher wikipedia;
  private final RestClient weather;

  public DemoApplication(ChatClient.Builder builder, WikipediaArticleFetcher wikipedia,
      @Value("${demo.weather-url:https://api.open-meteo.com}") String weatherUrl) {
    this.chat = builder.build();
    this.wikipedia = wikipedia;
    this.weather = RestClient.create(weatherUrl);
  }

  public static void main(String[] args) {
    SpringApplication.run(DemoApplication.class, args);
  }

  @Override
  public void run(ApplicationArguments arguments) {
    List<String> modes = arguments.getNonOptionArgs();
    for (String mode : modes.isEmpty() ? List.of("plain", "wiki", "weather") : modes) {
      String answer = switch (mode) {
        case "plain" -> this.chat.prompt().user(TENNIS).call().content();
        case "wiki" -> this.chat.prompt().user("Look this up on Wikipedia. " + TENNIS)
            .tools(this.wikipedia).call().content();
        case "weather" -> temperatureDemo(false);
        case "weather-method" -> temperatureDemo(true);
        default -> throw new IllegalArgumentException("Use plain, wiki, weather or weather-method");
      };
      System.out.println(answer);
    }
  }

  record Location(double latitude, double longitude) {}
  record Forecast(Current current) {}
  record Current(Double temperature_2m) {}

  private double fetchTemperature(Location location) {
    System.out.println("Weather lookup: " + location);
    Forecast result = this.weather.get().uri(builder -> builder.path("/v1/forecast")
        .queryParam("latitude", location.latitude()).queryParam("longitude", location.longitude())
        .queryParam("current", "temperature_2m").queryParam("temperature_unit", "celsius")
        .build()).retrieve().requiredBody(Forecast.class);
    return Objects.requireNonNull(result.current().temperature_2m(), "No temperature in response");
  }

  private ToolCallback temperatureFunction() {
    return FunctionToolCallback.builder("fetchTemperature", this::fetchTemperature)
        .description("Get the current air temperature in degrees Celsius for a latitude and longitude")
        .inputType(Location.class).build();
  }

  private ToolCallback temperatureMethod() {
    Method method = Objects.requireNonNull(ReflectionUtils.findMethod(DemoApplication.class,
        "fetchTemperature", Location.class));
    return MethodToolCallback.builder().toolDefinition(ToolDefinitions.builder(method)
        .description("Get the current air temperature in degrees Celsius for a latitude and longitude").build())
        .toolMethod(method).toolObject(this).build();
  }

  private String temperatureDemo(boolean useMethod) {
    ToolCallback temperature = useMethod ? temperatureMethod() : temperatureFunction();
    return this.chat.prompt().user("What are the current temperatures in Lisbon and Reykjavik?")
        .toolCallbacks(temperature).call().content();
  }
}
