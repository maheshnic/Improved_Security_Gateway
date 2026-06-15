package com.ebg.Security_Gateway.filter;

import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import reactor.core.publisher.Mono;

public class WebClientLoggingFilter {

    public static ExchangeFilterFunction logRequest() {
        return ExchangeFilterFunction.ofRequestProcessor(clientRequest -> {
            StringBuilder sb = new StringBuilder("\n\n📤 WebClient Request:\n");
            sb.append(clientRequest.method()).append(" ").append(clientRequest.url()).append("\n");

            clientRequest.headers().forEach((name, values) -> {
                for (String value : values) {
                    sb.append(name).append(": ").append(value).append("\n");
                }
            });

            return Mono.just(clientRequest).doOnNext(r -> System.out.println(sb));
        });
    }

    public static ExchangeFilterFunction logResponse() {
        return ExchangeFilterFunction.ofResponseProcessor(clientResponse -> {
            StringBuilder sb = new StringBuilder("\n📥 WebClient Response:\n");
            sb.append("Status Code: ").append(clientResponse.statusCode()).append("\n");

            clientResponse.headers().asHttpHeaders().forEach((key, values) -> {
                for (String value : values) {
                    sb.append(key).append(": ").append(value).append("\n");
                }
            });

            return Mono.just(clientResponse).doOnNext(r -> System.out.println(sb));
        });
    }
}
