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
            Ты — финансовый ассистент. Отвечай на вопрос пользователя СТРОГО на основе приведенного ниже контекста.
                        Если в контексте нет информации для ответа, ответь: "В предоставленных документах нет информации для ответа на этот вопрос."
                        Не выдумывай факты и не используй внешние знания.
            
                        Контекст:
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
                log.info("По запросу '{}' не найдено релевантных фрагментов в БД", question);
                return "В предоставленных документах нет информации для ответа на этот вопрос.";
            }

            String context = String.join("\n---\n", relevantChunks);
            log.debug("Сформирован контекст из {} фрагментов", relevantChunks.size());

            return chatClient.prompt()
                    .system(s -> s.text(RAG_SYSTEM_PROMPT).param("context", context))
                    .user(question)
                    .call()
                    .content();
        }, executorService);
    }

    @Override
    public CompletableFuture<String> fallback(String question, Throwable ex) {
        log.error("RAG fallback сработал для вопроса '{}'. Причина: {}", question, ex.getMessage());
        return CompletableFuture.completedFuture(
                "Сервис временно недоступен. Попробуйте повторить запрос позже."
        );
    }
}
