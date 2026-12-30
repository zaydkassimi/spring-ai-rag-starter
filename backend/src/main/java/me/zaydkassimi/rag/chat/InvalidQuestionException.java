package me.zaydkassimi.rag.chat;

/**
 * A chat question that cannot be answered as asked (null or blank).
 * Mapped to HTTP 400 by the API exception handler.
 */
public class InvalidQuestionException extends RuntimeException {

    public InvalidQuestionException(String message) {
        super(message);
    }
}
