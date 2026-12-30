package me.zaydkassimi.rag.web;

import java.time.Instant;

public record DocumentListItemResponse(String source, int chunks, Instant lastUploaded) {
}
