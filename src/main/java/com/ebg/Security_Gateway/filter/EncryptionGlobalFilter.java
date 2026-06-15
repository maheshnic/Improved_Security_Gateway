package com.ebg.Security_Gateway.filter;

import com.ebg.Security_Gateway.util.ResponseEncryptionService;
import lombok.RequiredArgsConstructor;
import org.reactivestreams.Publisher;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RequiredArgsConstructor
@Order(-700)
@Component
public class EncryptionGlobalFilter implements GlobalFilter {

    private final ResponseEncryptionService encryptionService;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        boolean encrypt = "true".equalsIgnoreCase(
                exchange.getRequest().getHeaders().getFirst("X-Encrypted"));

        if (!encrypt || exchange.getRequest().getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange);
        }

        var response = exchange.getResponse();
        var bufferFactory = response.bufferFactory();

        return chain.filter(
                exchange.mutate()
                        .response(new ServerHttpResponseDecorator(response) {

                            @Override
                            public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
                                return DataBufferUtils.join(Flux.from(body))
                                        .flatMap(buf -> {
                                            byte[] raw = new byte[buf.readableByteCount()];
                                            buf.read(raw);
                                            DataBufferUtils.release(buf);

                                            byte[] encrypted =
                                                    encryptionService.encryptIfRequired(
                                                            raw, getHeaders());

                                            getHeaders().remove(HttpHeaders.CONTENT_LENGTH);
                                            return super.writeWith(
                                                    Mono.just(bufferFactory.wrap(encrypted)));
                                        });
                            }
                        })
                        .build()
        );
    }
}
