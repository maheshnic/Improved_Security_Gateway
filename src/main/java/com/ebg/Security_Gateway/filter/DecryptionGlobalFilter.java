//package com.ebg.Security_Gateway.filter;
//
//import com.ebg.Security_Gateway.exception.GatewayErrorCode;
//import com.ebg.Security_Gateway.util.AESUtil;
//import com.ebg.Security_Gateway.util.ResponseEncryptionService;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.cloud.gateway.filter.GatewayFilterChain;
//import org.springframework.cloud.gateway.filter.GlobalFilter;
//import org.springframework.core.Ordered;
//import org.springframework.core.annotation.Order;
//import org.springframework.core.io.buffer.DataBuffer;
//import org.springframework.core.io.buffer.DataBufferUtils;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.HttpMethod;
//import org.springframework.http.MediaType;
//import org.springframework.http.client.MultipartBodyBuilder;
//import org.springframework.http.codec.multipart.FilePart;
//import org.springframework.http.codec.multipart.FormFieldPart;
//import org.springframework.http.codec.multipart.Part;
//import org.springframework.stereotype.Component;
//import org.springframework.web.reactive.function.BodyInserters;
//import org.springframework.web.reactive.function.client.WebClient;
//import org.springframework.web.server.ServerWebExchange;
//import reactor.core.publisher.Flux;
//import reactor.core.publisher.Mono;
//
//import java.nio.charset.StandardCharsets;
//import java.util.List;
//import java.util.Map;
//
//@Slf4j
//@Component
//@RequiredArgsConstructor
//@Order(Ordered.HIGHEST_PRECEDENCE + 4)
//public class DecryptionGlobalFilter implements GlobalFilter {
//
//    private final WebClient.Builder webClientBuilder;
//    private final ResponseEncryptionService encryptionService;
//
//    @Value("${spring.key}")
//    private String securityKey;
//
//    @Override
//    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
//        var req = exchange.getRequest();
//
//        if (req.getMethod() == HttpMethod.OPTIONS ||
//                !"true".equalsIgnoreCase(req.getHeaders().getFirst("X-Encrypted"))) {
//            return chain.filter(exchange);
//        }
//
//        if (req.getMethod() != HttpMethod.POST) {
//            return decryptPathOnly(exchange, chain);
//        }
//
//        var type = req.getHeaders().getContentType();
//
//        return MediaType.APPLICATION_JSON.isCompatibleWith(type)
//                ? decryptJsonInProcess(exchange, chain)
//                : MediaType.MULTIPART_FORM_DATA.isCompatibleWith(type)
//                ? decryptMultipartViaWebClient(exchange)
//                : chain.filter(exchange);
//    }
//
//    /* ================= JSON (IN-PROCESS) ================= */
//    private Mono<Void> decryptJsonInProcess(ServerWebExchange exchange, GatewayFilterChain chain) {
//        return DataBufferUtils.join(exchange.getRequest().getBody())
//                .flatMap(buffer -> {
//                    byte[] bytes = new byte[buffer.readableByteCount()];
//                    buffer.read(bytes);
//                    DataBufferUtils.release(buffer);
//
//                    String decrypted;
//                    try {
//                        decrypted = AESUtil.decrypt(
//                                new String(bytes, StandardCharsets.UTF_8),
//                                securityKey
//                        );
//                    } catch (Exception e) {
//                        log.error("JSON decryption failed", e);
//                        exchange.getAttributes().put("ERROR_CODE", GatewayErrorCode.INVALID_REQUEST);
//                        exchange.getAttributes().put("ERROR_MESSAGE", "Invalid encrypted JSON payload");
//                        return Mono.error(new RuntimeException("Invalid Encrypted JSON"));
//                    }
//
//                    byte[] outBytes = decrypted.getBytes(StandardCharsets.UTF_8);
//
//                    var mutatedRequest = exchange.getRequest().mutate()
//                            .headers(h -> {
//                                h.remove(HttpHeaders.CONTENT_LENGTH);
//                                h.setContentType(MediaType.APPLICATION_JSON);
//                            })
//                            .build();
//
//                    var decoratedRequest = new org.springframework.http.server.reactive.ServerHttpRequestDecorator(mutatedRequest) {
//                        @Override
//                        public Flux<DataBuffer> getBody() {
//                            DataBuffer buffer = exchange.getResponse()
//                                    .bufferFactory()
//                                    .wrap(outBytes);
//                            return Flux.just(buffer);
//                        }
//                    };
//
//                    return chain.filter(
//                            exchange.mutate().request(decoratedRequest).build()
//                    );
//                });
//    }
//
//    /* ================= MULTIPART (WEBCLIENT) ================= */
//    private Mono<Void> decryptMultipartViaWebClient(ServerWebExchange exchange) {
//        return exchange.getMultipartData()
//                .flatMap(parts -> {
//                    MultipartBodyBuilder builder = new MultipartBodyBuilder();
//
//                    for (Map.Entry<String, List<Part>> entry : parts.entrySet()) {
//                        String key = entry.getKey();
//
//                        for (Part part : entry.getValue()) {
//                            if (part instanceof FormFieldPart field) {
//                                try {
//                                    String value = "data".equals(key)
//                                            ? AESUtil.decrypt(field.value(), securityKey)
//                                            : field.value();
////                                    log.info("Data Key: {} Value:{}", key, value);
//                                    builder.part(key, value)
//                                            .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_PLAIN_VALUE);
//
//                                } catch (Exception e) {
//                                    log.error("Multipart decryption failed: {}", key, e);
//                                    exchange.getAttributes().put("ERROR_CODE", GatewayErrorCode.INVALID_REQUEST);
//                                    exchange.getAttributes().put("ERROR_MESSAGE", "Invalid encrypted multipart field: " + key);
//                                    return Mono.error(new RuntimeException("Invalid multipart field"));
//                                }
//                            } else if (part instanceof FilePart file) {
//                                builder.asyncPart(key, file.content(), DataBuffer.class)
//                                        .filename(file.filename())
//                                        .headers(h -> h.addAll(file.headers()));
//                            }
//                        }
//                    }
//
//                    String path = exchange.getRequest().getURI().getPath();
//                    String lbUri = determineServiceUri(path);
//
//                    return webClientBuilder.build()
//                            .method(exchange.getRequest().getMethod())
//                            .uri(lbUri + path)
//                            .headers(h -> {
//                                h.addAll(exchange.getRequest().getHeaders());
//                                h.remove(HttpHeaders.CONTENT_LENGTH);
//                            })
//                            .body(BodyInserters.fromMultipartData(builder.build()))
//                            .exchangeToMono(clientResponse -> {
//
//                                // ✅ Safety guard
//                                if (exchange.getResponse().isCommitted()) {
//                                    return Mono.empty();
//                                }
//
//                                // ✅ Preserve status
//                                exchange.getResponse().setStatusCode(clientResponse.statusCode());
//
//                                // ✅ Copy headers safely (skip Transfer-Encoding/Content-Length/Connection)
//                                HttpHeaders responseHeaders = exchange.getResponse().getHeaders();
//                                clientResponse.headers().asHttpHeaders().forEach((key, values) -> {
//                                    if (!HttpHeaders.TRANSFER_ENCODING.equalsIgnoreCase(key)
//                                            && !HttpHeaders.CONTENT_LENGTH.equalsIgnoreCase(key)
//                                            && !HttpHeaders.CONNECTION.equalsIgnoreCase(key)) {
//                                        responseHeaders.put(key, values);
//                                    }
//                                });
//
//                                // ✅ Stream body
//                                return exchange.getResponse().writeWith(
//                                        clientResponse.bodyToFlux(DataBuffer.class)
//                                                .collectList()
//                                                .flatMapMany(buffers -> {
//
//                                                    byte[] raw = mergeDataBuffers(buffers);
//
//                                                    byte[] encrypted =
//                                                            encryptionService.encryptIfRequired(
//                                                                    raw, clientResponse.headers().asHttpHeaders());
//
//                                                    exchange.getResponse().getHeaders()
//                                                            .putAll(clientResponse.headers().asHttpHeaders());
//
//                                                    exchange.getResponse().getHeaders()
//                                                            .remove(HttpHeaders.CONTENT_LENGTH);
//
//                                                    return Flux.just(
//                                                            exchange.getResponse()
//                                                                    .bufferFactory()
//                                                                    .wrap(encrypted));
//                                                })
//                                );
//
//                            });
//                })
//                .onErrorResume(ex -> {
//                    log.error("Multipart decryption/proxy failed", ex);
//                    exchange.getAttributes().put("ERROR_CODE", GatewayErrorCode.INVALID_REQUEST);
//                    exchange.getAttributes().put("ERROR_MESSAGE", "Invalid Multipart Request");
//                    return Mono.error(new RuntimeException("Invalid Multipart Request"));
//                });
//    }
//
//    /* ================= PATH ONLY ================= */
//    private Mono<Void> decryptPathOnly(ServerWebExchange exchange, GatewayFilterChain chain) {
//        try {
//            String decryptedPath = decryptPath(
//                    exchange.getRequest().getURI().getRawPath()
//            );
//
//            var mutatedRequest = exchange.getRequest()
//                    .mutate()
//                    .path(decryptedPath)
//                    .build();
//
//            return chain.filter(
//                    exchange.mutate().request(mutatedRequest).build()
//            );
//
//        } catch (Exception e) {
//
//            log.error("Encrypted path decryption failed", e);
//
//            exchange.getAttributes().put(
//                    "ERROR_CODE",
//                    GatewayErrorCode.INVALID_REQUEST
//            );
//
//            exchange.getAttributes().put(
//                    "ERROR_MESSAGE",
//                    "Invalid encrypted path"
//            );
//
//            return Mono.error(new RuntimeException("Invalid encrypted path"));
//        }
//    }
//
//
//    private String decryptPath(String rawPath) {
//
//        StringBuilder decrypted = new StringBuilder();
//
//        for (String segment : rawPath.split("/")) {
//
//            if (segment.isEmpty()) continue;
//
//            try {
//                // Attempt AES decryption for each path segment
//                decrypted.append("/")
//                        .append(AESUtil.decrypt(segment, securityKey));
//            } catch (Exception ex) {
//                // If decryption fails, keep original segment
//                decrypted.append("/")
//                        .append(segment);
//            }
//        }
//
//        // Normalize multiple slashes if any
//        return decrypted.toString().replaceAll("/{2,}", "/");
//    }
//
//    private byte[] mergeDataBuffers(List<? extends DataBuffer> buffers) {
//
//        if (buffers == null || buffers.isEmpty()) {
//            return new byte[0];
//        }
//
//        int totalSize = buffers.stream()
//                .mapToInt(DataBuffer::readableByteCount)
//                .sum();
//
//        byte[] result = new byte[totalSize];
//        int offset = 0;
//
//        for (DataBuffer buffer : buffers) {
//            int count = buffer.readableByteCount();
//            buffer.read(result, offset, count);
//            offset += count;
//            DataBufferUtils.release(buffer);
//        }
//
//        return result;
//    }
//
//    private String determineServiceUri(String path) {
//        if (path.startsWith("/ebg-portal/api/v1/bidder/")) return "lb://BIDDER-SERVICE";
//        if (path.startsWith("/ebg-portal/api/v1/department/")) return "lb://DEPARTMENT-SERVICE";
//        if (path.startsWith("/ebg-portal/api/v1/master/")) return "lb://MASTER-SERVICE";
//        if (path.startsWith("/ebg-portal/api/v1/document/")) return "lb://DOCUMENT-SERVICE";
//
//        return "lb://BIDDER-SERVICE";
//    }
//}
