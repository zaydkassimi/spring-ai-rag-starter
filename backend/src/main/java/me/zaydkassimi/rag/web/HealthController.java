package me.zaydkassimi.rag.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    public static final String PROJECT_NAME = "spring-ai-rag-starter";

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "project", PROJECT_NAME);
    }
}
