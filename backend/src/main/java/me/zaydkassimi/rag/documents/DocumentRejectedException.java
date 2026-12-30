package me.zaydkassimi.rag.documents;

/**
 * An upload that cannot be ingested (empty file, unsupported type, unreadable
 * content). Mapped to HTTP 400 by the API exception handler.
 */
public class DocumentRejectedException extends RuntimeException {

    public DocumentRejectedException(String message) {
        super(message);
    }

    public DocumentRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
