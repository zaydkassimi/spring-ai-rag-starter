package me.zaydkassimi.rag.web;

import java.util.List;

public record ChatAnswerResponse(String answer, List<ChatSource> sources) {
}
