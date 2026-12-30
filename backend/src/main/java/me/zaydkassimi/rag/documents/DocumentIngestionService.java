package me.zaydkassimi.rag.documents;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import me.zaydkassimi.rag.web.IngestDocumentResponse;
import org.apache.tika.exception.TikaException;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.SAXException;

@Service
public class DocumentIngestionService {

    private static final List<String> SUPPORTED_TYPES = List.of("pdf", "txt", "md");

    // Fixed width so MAX(uploadedAt) in SQL sorts chronologically.
    private static final DateTimeFormatter UPLOADED_AT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private final VectorStore vectorStore;
    private final TokenTextSplitter splitter = TokenTextSplitter.builder()
            .withChunkSize(800)
            .withKeepSeparator(true)
            .build();

    public DocumentIngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public IngestDocumentResponse ingest(MultipartFile file) {
        String source = file.getOriginalFilename();
        if (!isSupported(source)) {
            throw new DocumentRejectedException(
                    "Unsupported file type '" + source + "'. Supported types: pdf, txt, md.");
        }
        if (file.isEmpty()) {
            throw new DocumentRejectedException("File '" + source + "' is empty.");
        }

        List<Document> pages = read(file);
        String text = pages.stream()
                .map(Document::getText)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("\n"));
        if (text.isBlank()) {
            throw new DocumentRejectedException(
                    "File '" + source + "' contains no extractable text.");
        }

        List<Document> chunks = splitter.split(pages);
        String uploadedAt = UPLOADED_AT.format(Instant.now());
        for (int index = 0; index < chunks.size(); index++) {
            Map<String, Object> metadata = chunks.get(index).getMetadata();
            metadata.put("source", source);
            metadata.put("chunkIndex", index);
            metadata.put("uploadedAt", uploadedAt);
        }
        vectorStore.add(chunks);
        return new IngestDocumentResponse(source, chunks.size(), "INGESTED");
    }

    private static boolean isSupported(String filename) {
        if (filename == null) {
            return false;
        }
        int dot = filename.lastIndexOf('.');
        return dot >= 0 && SUPPORTED_TYPES.contains(filename.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static List<Document> read(MultipartFile file) {
        try {
            Resource resource = new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename();
                }
            };
            return new TikaDocumentReader(resource).get();
        } catch (IOException exception) {
            throw unreadable(file, exception);
        } catch (RuntimeException exception) {
            // TikaDocumentReader wraps every failure in a bare RuntimeException, so the
            // cause is what tells a corrupt upload (400) from a real bug (500).
            Throwable cause = exception.getCause();
            boolean uploadFailure = cause instanceof IOException
                    || cause instanceof TikaException
                    || cause instanceof SAXException;
            if (!uploadFailure) {
                throw exception;
            }
            throw unreadable(file, exception);
        }
    }

    private static DocumentRejectedException unreadable(MultipartFile file, Exception cause) {
        return new DocumentRejectedException(
                "Could not read file '" + file.getOriginalFilename() + "': " + cause.getMessage(), cause);
    }
}
