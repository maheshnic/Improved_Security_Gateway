package com.ebg.Security_Gateway.filter;

import com.ebg.Security_Gateway.config.SecurityGatewayProperties;
import com.ebg.Security_Gateway.exception.GatewayErrorCode;
import com.ebg.Security_Gateway.util.JwtValidatorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AuthenticationGlobalFilter implements GlobalFilter {

    private final JwtValidatorService jwtValidatorService;
    private final SecurityGatewayProperties securityProps;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        String path = exchange.getRequest().getURI().getPath();
        log.debug("Authentication Filter Path: {}", path);

        // 1️⃣ Public paths → skip auth
        boolean isPublicPath = securityProps.getPublicPrefixes().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));

        if (isPublicPath) {
            return chain.filter(exchange);
        }

        // 2️⃣ Authorization header required
        String authHeader = exchange.getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {

            exchange.getAttributes().put(
                    "AUTH_ERROR_CODE",
                    GatewayErrorCode.UNAUTHORIZED
            );

            exchange.getAttributes().put(
                    "AUTH_ERROR",
                    "Authorization header missing or invalid"
            );

            return Mono.error(new RuntimeException("Missing Authorization header"));
        }

        String token = authHeader.substring(7).trim();
        log.info("Authentication Token: {}, Token: {}", authHeader, token);

        // 3️⃣ Validate token
        return jwtValidatorService.validateUserToken(token)
                .onErrorMap(ex -> {
                    exchange.getAttributes().put(
                            "AUTH_ERROR_CODE",
                            GatewayErrorCode.AUTH_TOKEN_INVALID
                    );
                    exchange.getAttributes().put(
                            "AUTH_ERROR",
                            "Invalid or expired authentication token"
                    );
                    return ex;
                })
                .flatMap(claims -> {

                    String roleName = claims.get("rname") != null
                            ? claims.get("rname").toString()
                            : null;

                    if (roleName == null || roleName.isBlank()) {
                        throw forbidden("User role missing in token");
                    }

                    if (!isAuthorized(roleName, path)) {
                        throw forbidden("Access denied for role: " + roleName);
                    }

                    return chain.filter(exchange); // 🔥 downstream errors will NOT be misclassified
                });
    }

    private boolean isAuthorized(String roleName, String path) {

        roleName = roleName.toUpperCase();

        return switch (roleName) {
            case "USER" -> path.startsWith("/ebg-portal/api/v1/bidder/");
            case "CHECKER", "APPROVER" -> path.startsWith("/ebg-portal/api/v1/department/");
            default -> false;
        };
    }

    private RuntimeException unauthorized(String msg) {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, msg);
    }

    private RuntimeException forbidden(String msg) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, msg);
    }
}
