package fin.doc.assistant.api.service.impl;

import fin.doc.assistant.api.service.DocumentIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class DocumentIngestionServiceImpl implements DocumentIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestionServiceImpl.class);
    private final VectorStore vectorStore;

    public DocumentIngestionServiceImpl(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Загружает текстовый файл, режет его на куски (chunks) и сохраняет в векторную БД.
     */
    @Override
    public int ingestFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file must not be empty!");
        }

        String originalFilename = Objects.requireNonNullElse(file.getOriginalFilename(), "unknown");
        String contentType = Objects.requireNonNullElse(file.getContentType(), "application/octet-stream");
        log.info("Starting ingestion for file: '{}' (type: {}, size: {} bytes)", originalFilename, contentType, file.getSize());

        //1.Читаем файл
        Resource resource = file.getResource();
        List<Document> rawDocuments = extractDocuments(resource, originalFilename, contentType);

        if (rawDocuments.isEmpty()) {
            throw new IllegalArgumentException("No readable text extracted from file: " + originalFilename);
        }

        //2. Нарезаем на куски (Сргтлштп)
        //   // TokenTextSplitter режет текст по токенам (примерно 800 токенов на кусок)
        // Это нужно, чтобы влезть в контекстное окно модели и сохранить смысл.
        String uploadedAt = Instant.now().toString();
        rawDocuments.forEach(rawDocument -> {
            rawDocument.getMetadata().put("source", originalFilename);
            rawDocument.getMetadata().put("content_type", contentType);
            rawDocument.getMetadata().put("uploaded_at", uploadedAt);
        });

        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(30)
                .withMinChunkSizeChars(50)
                .withMinChunkLengthToEmbed(10)
                .build();
        List<Document> chunks = splitter.apply(rawDocuments);
        log.info("File '{}' split into {} chunks. Saving to pgvector...", originalFilename, chunks.size());

        //3. Сохраняем в PostgreSQL (Spring AI автоматически сделает эибеддинги через Groq)
        vectorStore.add(chunks);
        log.info("Successfully ingested '{}' into vector store", originalFilename);

        return chunks.size();
    }

    private List<Document> extractDocuments(Resource resource, String filename, String contentType) {
        boolean isPdf = contentType.contains("application/pdf")
                || filename.toLowerCase().endsWith(".pdf");

        if (isPdf) {
            log.debug("Using PagePdfDocumentReader for '{}'", filename);
            PagePdfDocumentReader pdfDocumentReader = new PagePdfDocumentReader(resource);
            return pdfDocumentReader.get();
        }

        log.debug("using TikaDocumentReader for '{}'", filename);
        TikaDocumentReader tikaDocumentReader = new TikaDocumentReader(resource);
        return tikaDocumentReader.get();
    }
}
