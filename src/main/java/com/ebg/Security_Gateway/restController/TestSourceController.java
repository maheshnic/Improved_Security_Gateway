package com.ebg.Security_Gateway.restController;

import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/gateway")
public class TestSourceController {

    @GetMapping("/test-source")
    public Mono<Map<String, Object>> testSource(ServerHttpRequest request) {

        String frontendHeader = request.getHeaders().getFirst("X-Frontend-Client");
        String encryptedHeader = request.getHeaders().getFirst("X-Encrypted");
        String userAgent = request.getHeaders().getFirst("User-Agent");

        Map<String, Object> response = new HashMap<>();
        response.put("frontendHeader", frontendHeader);
        response.put("isEncrypted", encryptedHeader);
        response.put("userAgent", userAgent);
        response.put("remoteAddress", request.getRemoteAddress());

        if (frontendHeader != null && frontendHeader.equals("portal-ui")) {
            response.put("isFrontend", true);
            response.put("message", "Request seems to be from the Frontend");
        } else {
            response.put("isFrontend", false);
            response.put("message", "This request does NOT seem to be from the Frontend");
        }

        return Mono.just(response);
    }
}

