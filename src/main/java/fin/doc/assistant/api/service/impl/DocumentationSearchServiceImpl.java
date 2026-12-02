package fin.doc.assistant.api.service.impl;

import fin.doc.assistant.api.service.DocumentationSearchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DocumentationSearchServiceImpl implements DocumentationSearchService {

    private static Logger logger = LoggerFactory.getLogger(DocumentationSearchServiceImpl.class);
    private final VectorStore vectorStore;

    public DocumentationSearchServiceImpl(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }


    @Override
    public List<String> search(String query) {
        logger.debug("Executing vector similarity search for query: '{}'", query);
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(3)
                .similarityThreshold(0.1)
                .build();

        return vectorStore.similaritySearch(request).stream()
                .map(Document::getText)
                .toList();
    }
}
