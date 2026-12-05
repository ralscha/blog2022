package com.example.demo;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class WikipediaArticleFetcher {
  record Result(List<Page> pages) {}
  record Page(String title, String extract) {}
  record Response(Result query) {}

  private final RestClient wikipedia;

  public WikipediaArticleFetcher(@Value("${demo.wiki-url:https://en.wikipedia.org}") String baseUrl) {
    this.wikipedia = RestClient.builder().baseUrl(baseUrl)
        .defaultHeader("User-Agent", "SpringAiBlogDemo/2.1 (https://blog.rasc.ch)").build();
  }

  @Tool(description = "Search English Wikipedia and return introductory extracts with their article titles")
  public String search(WikipediaQuery query) {
    System.out.println("Wikipedia lookup: " + query.searchQuery());
    var result = this.wikipedia.get().uri(builder -> builder.path("/w/api.php")
        .queryParam("action", "query").queryParam("generator", "search")
        .queryParam("gsrsearch", "{query}").queryParam("gsrlimit", 3)
        .queryParam("prop", "extracts").queryParam("exintro", 1).queryParam("explaintext", 1)
        .queryParam("exlimit", 3).queryParam("format", "json").queryParam("formatversion", 2)
        .build(query.searchQuery())).retrieve().requiredBody(Response.class);
    if (result.query() == null || result.query().pages() == null) {
      return "No matching Wikipedia articles.";
    }
    return result.query().pages().stream().filter(page -> Objects.nonNull(page.extract()))
        .map(page -> page.title() + "\n" + page.extract())
        .collect(Collectors.joining("\n\n"));
  }
}
