package me.zaydkassimi.rag.documents;

import java.time.Instant;
import java.util.List;

import me.zaydkassimi.rag.web.DocumentListItemResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DocumentQueryService {

    private static final String LIST_SQL = """
            SELECT metadata->>'source' AS source,
                   COUNT(*) AS chunks,
                   MAX(metadata->>'uploadedAt') AS last_uploaded
            FROM %s
            WHERE metadata->>'source' IS NOT NULL
            GROUP BY metadata->>'source'
            ORDER BY metadata->>'source'
            """;

    private final JdbcTemplate jdbcTemplate;
    private final String tableName;

    public DocumentQueryService(JdbcTemplate jdbcTemplate,
            @Value("${spring.ai.vectorstore.pgvector.table-name:vector_store}") String tableName) {
        this.jdbcTemplate = jdbcTemplate;
        this.tableName = tableName;
    }

    public List<DocumentListItemResponse> list() {
        return jdbcTemplate.query(LIST_SQL.formatted(tableName), (resultSet, rowNum) -> {
            String lastUploaded = resultSet.getString("last_uploaded");
            return new DocumentListItemResponse(
                    resultSet.getString("source"),
                    resultSet.getInt("chunks"),
                    lastUploaded == null ? null : Instant.parse(lastUploaded));
        });
    }
}
