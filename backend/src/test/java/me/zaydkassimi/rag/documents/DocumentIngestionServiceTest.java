package me.zaydkassimi.rag.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import me.zaydkassimi.rag.web.IngestDocumentResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.mock.web.MockMultipartFile;

class DocumentIngestionServiceTest {

    private final VectorStore vectorStore = mock(VectorStore.class);
    private final DocumentIngestionService service = new DocumentIngestionService(vectorStore);

    @Test
    void storesChunksWithSourceIndexAndUploadTimeMetadata() {
        MockMultipartFile file = textFile("notes.txt",
                "The quick brown fox jumps over the lazy dog. ".repeat(200));

        IngestDocumentResponse response = service.ingest(file);

        List<Document> chunks = capturedChunks();
        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(response.source()).isEqualTo("notes.txt");
        assertThat(response.chunks()).isEqualTo(chunks.size());
        assertThat(response.status()).isEqualTo("INGESTED");

        for (int index = 0; index < chunks.size(); index++) {
            Map<String, Object> metadata = chunks.get(index).getMetadata();
            assertThat(metadata)
                    .containsEntry("source", "notes.txt")
                    .containsEntry("chunkIndex", index)
                    .containsKey("uploadedAt");
        }

        Set<Object> uploadTimes = chunks.stream()
                .map(chunk -> chunk.getMetadata().get("uploadedAt"))
                .collect(Collectors.toSet());
        assertThat(uploadTimes).hasSize(1);
        Object uploadedAt = uploadTimes.iterator().next();
        assertThatCode(() -> Instant.parse(uploadedAt.toString())).doesNotThrowAnyException();
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile file = textFile("empty.txt", "");

        assertThatThrownBy(() -> service.ingest(file))
                .isInstanceOf(DocumentRejectedException.class)
                .hasMessageContaining("'empty.txt' is empty");
    }

    @Test
    void rejectsUnsupportedFileType() {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png",
                new byte[] { 1, 2, 3 });

        assertThatThrownBy(() -> service.ingest(file))
                .isInstanceOf(DocumentRejectedException.class)
                .hasMessageContaining("Supported types: pdf, txt, md");
    }

    @Test
    void rejectsFileWithoutExtractableText() {
        MockMultipartFile file = textFile("blank.txt", "   \n\t  ");

        assertThatThrownBy(() -> service.ingest(file))
                .isInstanceOf(DocumentRejectedException.class)
                .hasMessageContaining("no extractable text");
    }

    private static MockMultipartFile textFile(String name, String content) {
        return new MockMultipartFile("file", name, "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private List<Document> capturedChunks() {
        ArgumentCaptor<List<Document>> captor = ArgumentCaptor.forClass(List.class);
        verify(vectorStore).add(captor.capture());
        return captor.getValue();
    }
}
