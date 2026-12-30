package me.zaydkassimi.rag.web;

import me.zaydkassimi.rag.documents.DocumentRejectedException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(DocumentRejectedException.class)
    public ResponseEntity<ApiError> handleRejected(DocumentRejectedException exception) {
        return ResponseEntity.badRequest().body(new ApiError(exception.getMessage()));
    }
}
