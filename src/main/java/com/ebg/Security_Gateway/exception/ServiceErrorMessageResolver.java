package com.ebg.Security_Gateway.exception;

import com.ebg.Security_Gateway.config.ServiceErrorMessageProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ServiceErrorMessageResolver {

    private final ServiceErrorMessageProperties properties;

    public String resolve(String serviceId) {
        if (serviceId == null || serviceId.isBlank()) {
            return "Requested service is currently unavailable!!!";
        }
        return properties.getErrorMessages()
                .getOrDefault(serviceId.toUpperCase(),
                serviceId + " is currently unavailable!!!"
        );
    }
}

