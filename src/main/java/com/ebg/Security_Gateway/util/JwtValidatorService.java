package com.ebg.Security_Gateway.util;

import com.ebg.Security_Gateway.exception.JwtExpiredException;
import com.ebg.Security_Gateway.exception.JwtInvalidException;
import com.ebg.Security_Gateway.exception.JwtRevokedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.Base64;

@Slf4j
@Service
@RequiredArgsConstructor
public class JwtValidatorService {

    private final ReactiveRedisTemplate<String, String> redis;

    @Value("${spring.key}")
    private String secretKey;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public Mono<Claims> validateUserToken(String token) {
        return Mono.defer(() -> {
            try {
                Claims claims = Jwts.parser()
                        .verifyWith(getSigningKey())
                        .build()
                        .parseSignedClaims(token)
                        .getPayload();

                String jti = claims.getId();
                if (jti == null || jti.isBlank()) {
                    log.warn("User token missing jti");
                    return Mono.error(new JwtInvalidException("Missing jti", null));
                }

                return redis.hasKey("jwt:jti:" + jti)
                        .flatMap(exists -> {
                            if (!exists) {
                                log.warn("User token revoked: {}", jti);
                                return Mono.error(new JwtRevokedException("Token revoked"));
                            }
                            return Mono.just(claims);
                        });

            } catch (ExpiredJwtException e) {
                log.warn("User token expired at {}", e.getClaims().getExpiration());
                return Mono.error(new JwtExpiredException("Token expired", e));

            } catch (JwtException e) {
                log.warn("Invalid user token: {}", e.getMessage());
                return Mono.error(new JwtInvalidException("Invalid token", e));

            } catch (Exception e) {
                log.error("Unexpected JWT validation error", e);
                return Mono.error(e);
            }
        });
    }
}
