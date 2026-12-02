package fin.doc.assistant.api.service;

import org.springframework.web.multipart.MultipartFile;

public interface DocumentIngestionService {
    int ingestFile(MultipartFile filePath);
}
