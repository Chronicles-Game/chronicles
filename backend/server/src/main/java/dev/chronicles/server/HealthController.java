package dev.chronicles.server;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HealthController {
    @GetMapping(value = "/health", produces = "text/plain")
    String health() {
        return "UP";
    }
}
