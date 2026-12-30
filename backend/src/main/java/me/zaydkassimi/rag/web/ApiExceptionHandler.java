package me.zaydkassimi.rag.web;

import me.zaydkassimi.rag.chat.InvalidQuestionException;
import me.zaydkassimi.rag.documents.DocumentRejectedException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    // Both rejections carry their own user-facing message and map to the same 400.
    @ExceptionHandler({DocumentRejectedException.class, InvalidQuestionException.class})
    public ResponseEntity<ApiError> handleBadRequest(RuntimeException exception) {
        return ResponseEntity.badRequest().body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest().body(new ApiError("Request body is missing or malformed."));
    }
}
