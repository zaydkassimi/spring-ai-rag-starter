package me.zaydkassimi.rag.web;

import java.util.List;

import me.zaydkassimi.rag.documents.DocumentIngestionService;
import me.zaydkassimi.rag.documents.DocumentQueryService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentIngestionService ingestionService;
    private final DocumentQueryService queryService;

    public DocumentController(DocumentIngestionService ingestionService, DocumentQueryService queryService) {
        this.ingestionService = ingestionService;
        this.queryService = queryService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public IngestDocumentResponse upload(@RequestParam("file") MultipartFile file) {
        return ingestionService.ingest(file);
    }

    @GetMapping
    public List<DocumentListItemResponse> list() {
        return queryService.list();
    }
}
