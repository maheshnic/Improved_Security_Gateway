package com.ebg.Security_Gateway.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "api_log")
public class ApiLog {

    @Id
    private Long id;

    private String requestId;

    @Column("request_timestamp")
    private LocalDateTime requestTimestamp;

    @Column("request_method")
    private String requestMethod;

    @Column("request_path")
    private String requestPath;

    private String queryParams;
    private String headers;
    private String requestBody;
    private String username;
    private String authorizationHeader;

    private String responseBody;

    @Column("response_status")
    private Integer responseStatus;

    @Column("response_headers")
    private String responseHeaders;

    @Column("duration_ms")
    private Long durationMs;

    @Column("error_message")
    private String errorMessage;

    @Column("client_ip")
    private String clientIp;
}
