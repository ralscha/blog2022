package com.example.demo;

import java.nio.file.Path;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

@SpringBootApplication
public class DemoApplication implements ApplicationRunner {
  private static final String QUESTION = "What are the main causes of climate change?";
  private static final List<String> REPORTS = List.of(
      "https://www.ipcc.ch/site/assets/uploads/2025/01/2407_CDR_CCUS_Report.pdf",
      "https://www.ipcc.ch/site/assets/uploads/2023/07/IPCC_2023_Workshop_Report_Scenarios.pdf",
      "https://www.ipcc.ch/site/assets/uploads/2018/05/EMR_TGICA_Future.pdf",
      "https://www.ipcc.ch/site/assets/uploads/2018/02/IPCC_2017_EMR_Scenarios.pdf",
      "https://www.ipcc.ch/report/ar6/wg3/downloads/report/IPCC_AR6_WGIII_FullReport.pdf",
      "https://www.ipcc.ch/report/ar6/wg2/downloads/report/IPCC_AR6_WGII_FullReport.pdf",
      "https://www.ipcc.ch/report/ar6/syr/downloads/report/IPCC_AR6_SYR_FullVolume.pdf",
      "https://www.ipcc.ch/report/ar6/wg1/downloads/report/IPCC_AR6_WGI_FullReport.pdf",
      "https://www.ipcc.ch/site/assets/uploads/sites/2/2022/06/SPM_version_report_LR.pdf",
      "https://www.ipcc.ch/site/assets/uploads/sites/2/2022/06/SR15_Chapter_1_HR.pdf",
      "https://www.ipcc.ch/site/assets/uploads/sites/2/2022/06/SR15_Chapter_2_LR.pdf",
      "https://www.ipcc.ch/site/assets/uploads/sites/2/2022/06/SR15_Chapter_3_LR.pdf",
      "https://www.ipcc.ch/site/assets/uploads/sites/2/2022/06/SR15_Chapter_4_LR.pdf",
      "https://www.ipcc.ch/site/assets/uploads/sites/2/2022/06/SR15_Chapter_5_LR.pdf",
      "https://www.ipcc.ch/site/assets/uploads/sites/2/2022/06/SR15_AnnexI.pdf");

  private final ChatClient chat;
  private final VectorStore store;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate transaction;
  private final RestClient http = RestClient.create();
  private final TokenTextSplitter splitter = TokenTextSplitter.builder()
      .withChunkSize(800).withChunkOverlap(80).build();

  public DemoApplication(ChatClient.Builder builder, VectorStore store, JdbcTemplate jdbc,
      TransactionTemplate transaction) {
    this.chat = builder.build();
    this.store = store;
    this.jdbc = jdbc;
    this.transaction = transaction;
  }

  public static void main(String[] args) {
    SpringApplication.run(DemoApplication.class, args).close();
  }

  @Override
  public void run(ApplicationArguments arguments) {
    List<String> args = arguments.getNonOptionArgs();
    if (args.isEmpty()) {
      REPORTS.forEach(this::index);
      for (String mode : List.of("basic", "filtered", "rewrite", "expand")) {
        ask(mode, QUESTION);
      }
    }
    else if (args.size() == 2 && args.getFirst().equals("index")) {
      index(args.get(1));
    }
    else if (args.size() >= 3 && args.getFirst().equals("ask")) {
      ask(args.get(1), String.join(" ", args.subList(2, args.size())));
    }
    else {
      throw new IllegalArgumentException("Use index <PDF path or HTTPS URL> or ask <basic|filtered|rewrite|expand> <question>");
    }
  }

  private void index(String location) {
    Resource pdf;
    String source;
    if (location.startsWith("https://")) {
      source = location;
      byte[] bytes = this.http.get().uri(location).retrieve().requiredBody(byte[].class);
      pdf = new ByteArrayResource(bytes) {
        @Override public String getFilename() { return location; }
      };
    }
    else {
      Path path = Path.of(location).toAbsolutePath().normalize();
      source = path.toString();
      pdf = new FileSystemResource(path);
    }

    var reader = new PagePdfDocumentReader(pdf,
        PdfDocumentReaderConfig.builder().withPagesPerDocument(1).build());
    List<Document> chunks = this.splitter.apply(reader.read()).stream()
        .map(chunk -> chunk.mutate().metadata("report_source", source).build()).toList();
    if (chunks.isEmpty()) {
      throw new IllegalArgumentException("No extractable text in " + source);
    }
    this.transaction.executeWithoutResult(status -> {
      this.jdbc.queryForList("select pg_advisory_xact_lock(hashtextextended(?, 0))", source);
      this.store.delete(new FilterExpressionBuilder().eq("report_source", source).build());
      this.store.add(chunks);
    });
    System.out.printf("Indexed %d chunks from %s%n", chunks.size(), source);
  }

  private void ask(String mode, String question) {
    Advisor advisor = switch (mode) {
      case "basic" -> QuestionAnswerAdvisor.builder(this.store).build();
      case "filtered" -> QuestionAnswerAdvisor.builder(this.store)
          .searchRequest(SearchRequest.builder().topK(20).similarityThreshold(0.6).build()).build();
      case "rewrite" -> RetrievalAugmentationAdvisor.builder().taskExecutor(Runnable::run)
          .queryTransformers(RewriteQueryTransformer.builder().chatClientBuilder(this.chat.mutate()).build())
          .documentRetriever(retriever()).build();
      case "expand" -> RetrievalAugmentationAdvisor.builder().taskExecutor(Runnable::run)
          .queryExpander(MultiQueryExpander.builder().chatClientBuilder(this.chat.mutate())
              .numberOfQueries(3).includeOriginal(true).build())
          .documentRetriever(retriever()).build();
      default -> throw new IllegalArgumentException("Unknown retrieval mode: " + mode);
    };
    System.out.println(this.chat.prompt().advisors(advisor).user(question).call().content());
  }

  private VectorStoreDocumentRetriever retriever() {
    return VectorStoreDocumentRetriever.builder().vectorStore(this.store)
        .topK(20).similarityThreshold(0.5).build();
  }
}
