package fin.doc.assistant.api.service.impl;

import fin.doc.assistant.api.service.DocumentationSearchService;
import fin.doc.assistant.api.service.RagService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class RagServiceImpl implements RagService {
    private static final Logger log = LoggerFactory.getLogger(RagServiceImpl.class);
    private final ChatClient chatClient;
    private final DocumentationSearchService documentationSearchService;
    private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();
    private static final String RAG_SYSTEM_PROMPT = """
                You are a financial assistant. Answer the user's question STRICTLY based on the context provided below.
                If the context does not contain enough information to answer the question, respond with:
                "The provided documents do not contain information to answer this question."
                Do not fabricate facts or rely on external knowledge.
            
                Context:
                {context}
            """;

    public RagServiceImpl(ChatClient.Builder clientBuilder, DocumentationSearchService documentationSearchService) {
        this.chatClient = clientBuilder.build();
        this.documentationSearchService = documentationSearchService;
    }


    @Override
    @CircuitBreaker(name = "limCircuitBreaker", fallbackMethod = "fallback")
    @Retry(name = "limRetry")
    public CompletableFuture<String> askAsync(String question) {
        return CompletableFuture.supplyAsync(() -> {
            List<String> relevantChunks = documentationSearchService.search(question);
            if (relevantChunks.isEmpty()) {
                log.info("No relevant document chunks found in vector store for query: '{}'", question);
                return "The provided documents do not contain information to answer this question.";
            }

            String context = String.join("\n---\n", relevantChunks);
            log.debug("Built context from {} retrieved chunks", relevantChunks.size());

            return chatClient.prompt()
                    .system(s -> s.text(RAG_SYSTEM_PROMPT).param("context", context))
                    .user(question)
                    .call()
                    .content();
        }, executorService);
    }

    @Override
    public CompletableFuture<String> fallback(String question, Throwable ex) {
        log.error("RAG fallback triggered for question '{}'. Reason: {}", question, ex.getMessage());
        return CompletableFuture.completedFuture(
                "The service is temporarily unavailable. Please try again later."
        );
    }
}
