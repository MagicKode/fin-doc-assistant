package fin.doc.assistant.api.chat.controller;

import fin.doc.assistant.api.chat.dto.DocumentIngestResponse;
import fin.doc.assistant.api.chat.dto.FinancialReport;
import fin.doc.assistant.api.service.DocumentIngestionService;
import fin.doc.assistant.api.service.DocumentationSearchService;
import fin.doc.assistant.api.service.RagService;
import fin.doc.assistant.api.service.impl.FinancialExtractionServiceImpl;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.swing.text.html.parser.Entity;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Простейший контроллер для проверки работы Spring AI + OpenAI.
 * Это "Hello World" для LLM-инженерии: мы отправляем вопрос,
 * получаем ответ от GPT-4o-mini.
 */

@RestController
@RequestMapping("/api/v1")
@Validated
public class ChatController {
    private final FinancialExtractionServiceImpl financialExtractionServiceImpl;
    private final DocumentIngestionService documentIngestionService;
    private final DocumentationSearchService documentationSearchService;
    private final RagService ragService;

    public ChatController(FinancialExtractionServiceImpl financialExtractionServiceImpl, DocumentIngestionService documentIngestionService, DocumentationSearchService documentationSearchService, RagService ragService) {
        this.financialExtractionServiceImpl = financialExtractionServiceImpl;
        this.documentIngestionService = documentIngestionService;
        this.documentationSearchService = documentationSearchService;
        this.ragService = ragService;
    }

    @GetMapping("/chat")
    public CompletableFuture<FinancialReport> chat(@RequestParam @NotBlank(message = "Сообщение не должно быть пустым") String message) {
        return financialExtractionServiceImpl.extractAsync(message);
    }

    @PostMapping(value = "/ingest", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentIngestResponse> ingestDocument(@RequestParam("file") MultipartFile file) {
        int chunksCount = documentIngestionService.ingestFile(file);
        DocumentIngestResponse response = new DocumentIngestResponse(
                "success",
                Objects.requireNonNullElse(file.getOriginalFilename(), "unknown"),
                chunksCount
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/search")
    public List<String> search(@RequestParam @NotBlank String query) {
        return documentationSearchService.search(query);
    }

    @GetMapping("/ask")
    public CompletableFuture<String> ask(@RequestParam @NotBlank(message = "Вопрос не должен быть пустым") String question) {
        return ragService.askAsync(question);
    }
}
