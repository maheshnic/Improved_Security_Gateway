package com.ebg.Security_Gateway.repository;

import com.ebg.Security_Gateway.model.ApiLog;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface ApiLogRepository extends ReactiveCrudRepository<ApiLog, Long> {
    Mono<ApiLog> findByRequestId(String requestId);
}

