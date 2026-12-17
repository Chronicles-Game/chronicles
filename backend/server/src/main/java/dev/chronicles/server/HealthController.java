package dev.chronicles.server;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
class HealthController {
    @GetMapping(value = "/api/v1/health", produces = "application/json")
    Map<String, Object> apiHealth() {
        return Map.of("status", "UP", "apiVersion", 1);
    }

    @GetMapping(value = "/health", produces = "text/plain")
    String health() {
        return "UP";
    }
}
