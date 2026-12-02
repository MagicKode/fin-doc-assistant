package fin.doc.assistant.api.chat.dto;

public record DocumentIngestResponse(
        String status,
        String fileName,
        int chunksCreated
) {
}
