package dev.chronicles.server.security;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Foundation-only diagnostic; not a player account or a gameplay endpoint. */
@RestController
class LocalSecurityProbeController {

    @GetMapping(value = "/api/v1/dev/security-check", produces = "application/json")
    Map<String, Object> check() {
        return Map.of("authenticated", true, "mode", "LOCAL_DEV");
    }
}
