package fin.doc.assistant.api.service;

import java.util.concurrent.CompletableFuture;

public interface RagService {
    CompletableFuture<String> askAsync(String question);
    CompletableFuture<String> fallback(String question, Throwable ex);
}
