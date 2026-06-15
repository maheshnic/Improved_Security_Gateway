package com.ebg.Security_Gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "service")
public class ServiceErrorMessageProperties {

    private Map<String, String> errorMessages;
}
