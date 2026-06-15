package com.ebg.Security_Gateway.advanceFilters;

import com.ebg.Security_Gateway.exception.GatewayErrorCode;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Set;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class IpRestrictionFilter implements GlobalFilter {

    private static final Set<String> BLOCKED_IPS =
            Set.of("192.168.1.10", "10.0.0.5");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        String ip = exchange.getRequest()
                .getRemoteAddress()
                .getAddress()
                .getHostAddress();

        if (BLOCKED_IPS.contains(ip)) {

            exchange.getAttributes().put("ERROR_CODE",
                    GatewayErrorCode.IP_BLOCKED);

            exchange.getAttributes().put("ERROR_MESSAGE",
                    "Access blocked from this IP address");

            return Mono.error(new RuntimeException("IP blocked"));
        }

        return chain.filter(exchange);
    }
}

