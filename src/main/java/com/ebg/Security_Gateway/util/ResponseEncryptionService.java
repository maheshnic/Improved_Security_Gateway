package com.ebg.Security_Gateway.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResponseEncryptionService {

    private final ObjectMapper objectMapper;

    @Value("${spring.key}")
    private String securityKey;

    public byte[] encryptIfRequired(byte[] body, HttpHeaders headers) {

        if (body == null || body.length == 0) {
            return body;
        }

        MediaType contentType = resolveContentType(headers, body);

        if (!MediaType.APPLICATION_JSON.includes(contentType)) {
            return body;
        }

        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode dataNode = root.get("data");

            if (dataNode != null && !dataNode.isNull()) {
                String encrypted =
                        AESUtil.encrypt(dataNode.toString(), securityKey);
                ((ObjectNode) root).put("data", encrypted);
            }

            return objectMapper.writeValueAsBytes(root);

        } catch (Exception e) {
            log.error("Response encryption failed", e);
            throw new RuntimeException("Response encryption failed", e);
        }
    }

    private MediaType resolveContentType(HttpHeaders headers, byte[] body) {
        try {
            String ct = headers.getFirst(HttpHeaders.CONTENT_TYPE);
            if (ct != null) {
                return MediaType.parseMediaType(ct);
            }
        } catch (Exception ignored) {}

        String raw = new String(body, StandardCharsets.UTF_8).trim();
        return (raw.startsWith("{") || raw.startsWith("["))
                ? MediaType.APPLICATION_JSON
                : MediaType.TEXT_PLAIN;
    }
}
