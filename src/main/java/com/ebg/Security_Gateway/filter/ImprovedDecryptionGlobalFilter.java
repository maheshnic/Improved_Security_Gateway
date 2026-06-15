package com.ebg.Security_Gateway.filter;

import com.ebg.Security_Gateway.util.AESUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.factory.rewrite.CachedBodyOutputMessage;
import org.springframework.cloud.gateway.support.BodyInserterContext;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.*;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.client.reactive.ClientHttpRequest;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.http.codec.multipart.FormFieldPart;
import org.springframework.http.codec.multipart.Part;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE + 4)
public class ImprovedDecryptionGlobalFilter implements GlobalFilter {
    private final ObjectMapper objectMapper;

    @Value("${spring.key}")
    private String securityKey;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        if (!"true".equalsIgnoreCase(request.getHeaders().getFirst("X-Encrypted"))) {
            return chain.filter(exchange);
        }

        MediaType contentType = request.getHeaders().getContentType();
        HttpMethod method = request.getMethod();

        if (method != HttpMethod.POST && method != HttpMethod.PUT && method != HttpMethod.DELETE) {
            // Handle query param decryption and path decryption
            URI decryptedUri = decryptUriPathAndQueryParams(request);
            ServerHttpRequest mutatedRequest = request.mutate().uri(decryptedUri).build();
            ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();
            return chain.filter(mutatedExchange);
        }

        if (MediaType.MULTIPART_FORM_DATA.isCompatibleWith(contentType)) {
            return handleMultipart(exchange, chain);
        } else {
            return handleJson(exchange, chain);
        }
    }

    private Mono<Void> handleJson(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        return DataBufferUtils.join(request.getBody())
                .flatMap(buffer -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    DataBufferUtils.release(buffer);
                    try {
                        String encrypted = new String(bytes, StandardCharsets.UTF_8);
                        String decrypted = AESUtil.decrypt(encrypted, securityKey);
                        log.debug("Decrypted JSON: {}", decrypted);

                        byte[] decryptedBytes = decrypted.getBytes(StandardCharsets.UTF_8);
                        // Mutate headers using request.mutate()
                        ServerHttpRequest mutatedRequest = request.mutate()
                                .headers(httpHeaders -> {
                                    httpHeaders.setContentType(MediaType.APPLICATION_JSON);
                                    httpHeaders.setContentLength(decryptedBytes.length);

                                })
                                .build();
                        // Decorate request to return decrypted body stream
                        ServerHttpRequestDecorator decorator = new ServerHttpRequestDecorator(mutatedRequest) {
                            @Override
                            public Flux<DataBuffer> getBody() {
                                return Flux.just(exchange.getResponse().bufferFactory().wrap(decryptedBytes));
                            }
                        };
                        return chain.filter(exchange.mutate().request(decorator).build());
                    } catch (Exception e) {
                        log.error("Decryption failed", e);
                        return onError(exchange, "Decryption failed");
                    }
                })
                .switchIfEmpty(Mono.defer(() -> chain.filter(exchange))); // Fallback for empty body requests
    }

    private Mono<Void> handleMultipart(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        return exchange.getMultipartData().flatMap(parts -> {
            MultipartBodyBuilder builder = new MultipartBodyBuilder();
            for (Map.Entry<String, List<Part>> entry : parts.entrySet()) {
                String partKey = entry.getKey();
                for (Part part : entry.getValue()) {
                    if (part instanceof FormFieldPart formFieldPart && partKey.equals("data")) {
                        try {
                            String decryptedJson = AESUtil.decrypt(formFieldPart.value(), securityKey);
                            log.debug("Decrypted JSON: {}", decryptedJson);
                            Map<String, Object> decryptedMap = objectMapper.readValue(decryptedJson, Map.class);
                            decryptedMap.forEach((k, v) -> {
                                builder.part(k, v);
                                log.debug("Added decrypted field: {} = {}", k, v);
                            });
                        } catch (Exception e) {
                            log.error("Failed to decrypt JSON field", e);
                            return onError(exchange, "Failed to decrypt JSON field");
                        }
                    } else if (part instanceof FilePart filePart) {
                        builder.asyncPart(partKey, filePart.content(), DataBuffer.class)
                                .filename(filePart.filename())
                                .header(HttpHeaders.CONTENT_DISPOSITION,
                                        "form-data; name=\"" + partKey + "\"; filename=\"" + filePart.filename() + "\"")
                                .header(HttpHeaders.CONTENT_TYPE,
                                        filePart.headers().getContentType() != null
                                                ? Objects.requireNonNull(filePart.headers().getContentType()).toString()
                                                : MediaType.APPLICATION_OCTET_STREAM_VALUE);
                        log.debug("📎 Added file part: {} = {}", partKey, filePart.filename());
                    }
                }
            }

            HttpHeaders headers = new HttpHeaders();
            headers.addAll(request.getHeaders());
            headers.remove(HttpHeaders.CONTENT_LENGTH);
            // Boundary will be automatically appended to Content-Type when the multipart builder writes to the output message
            CachedBodyOutputMessage outputMessage = new CachedBodyOutputMessage(exchange, headers);
            return BodyInserters.fromMultipartData(builder.build())
                    .insert((ClientHttpRequest) outputMessage, new BodyInserterContext())
                    .then(Mono.defer(() -> {
                        ServerHttpRequest mutatedRequest = new ServerHttpRequestDecorator(request) {
                            @Override
                            public HttpHeaders getHeaders() {
                                return headers;
                            }
                            @Override
                            public Flux<DataBuffer> getBody() {
                                return outputMessage.getBody();
                            }
                        };
                        return chain.filter(exchange.mutate().request(mutatedRequest).build());
                    }));
        });
    }

    private Mono<Void> onError(ServerWebExchange exchange, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.BAD_REQUEST);
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private URI decryptUriPathAndQueryParams(ServerHttpRequest request) {
        URI uri = request.getURI();

        // 1. Decrypt query parameters
        Map<String, List<String>> originalParams = request.getQueryParams();
        Map<String, String> decryptedParams = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : originalParams.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue().get(0);
            try {
                String decryptedValue = AESUtil.decrypt(value, securityKey);
                decryptedParams.put(key, decryptedValue);
                log.debug("Decrypted query param: {} = {}", key, decryptedValue);
            } catch (Exception e) {
                log.warn("Failed to decrypt query param: {} = {}, using original", key, value, e);
                decryptedParams.put(key, value);
            }
        }

        // 2. Decrypt eligible path segments
        String rawPath = uri.getRawPath(); // preserves %2F
        String[] rawSegments = rawPath.split("/");
        StringBuilder decryptedPathBuilder = new StringBuilder();
        for (String rawSegment : rawSegments) {
            if (rawSegment.isEmpty()) {
                decryptedPathBuilder.append("/");
                continue;
            }
            boolean decrypted = false;
            if (rawSegment.length() >= 24 && rawSegment.matches("^[A-Za-z0-9%]+$")) {
                try {
                    String decodedSegment = URLDecoder.decode(rawSegment, StandardCharsets.UTF_8);
                    // Optional stricter heuristic (encrypted segments usually don't contain `-` or `_`)
                    if (!decodedSegment.contains("-") && !decodedSegment.contains("_")) {
                        String decryptedSegment = AESUtil.decrypt(decodedSegment, securityKey);
                        String safeSegment = UriComponentsBuilder.newInstance()
                                .pathSegment(decryptedSegment)
                                .build()
                                .getPath()
                                .substring(1); // remove leading slash
                        decryptedPathBuilder.append("/").append(safeSegment);
                        log.debug("Decrypted path segment: {} -> {}", rawSegment, decryptedSegment);
                        decrypted = true;
                    }
                } catch (Exception e) {
                    log.warn("Failed to decrypt path segment '{}', using original", rawSegment, e);
                }
            }
            if (!decrypted) {
                decryptedPathBuilder.append("/").append(rawSegment);
            }
        }
        String finalDecryptedPath = decryptedPathBuilder.toString();

        // 3. Rebuild the URI
        UriComponentsBuilder builder = UriComponentsBuilder.newInstance()
                .scheme(uri.getScheme())
                .host(uri.getHost())
                .port(uri.getPort())
                .path(finalDecryptedPath);
        if (!decryptedParams.isEmpty()) {
            decryptedParams.forEach(builder::queryParam);
        }
        return builder.build(true).toUri(); // true => encode components safely
    }
}
