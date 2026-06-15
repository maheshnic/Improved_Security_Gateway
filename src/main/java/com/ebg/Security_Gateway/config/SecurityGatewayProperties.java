package com.ebg.Security_Gateway.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "security.gateway")
public class SecurityGatewayProperties {

    private String prefix;
    private String version;
    private List<String> publicPrefixesBase;

    private List<String> publicPrefixes;          // final computed list

    @PostConstruct
    public void buildPublicPrefixes() {
        List<String> finalList = new ArrayList<>();

        // Build: /rec-portal/api/v1/<module>/public/
        for (String module : publicPrefixesBase) {
            finalList.add("/" + prefix + "/" + version + "/" + module + "/public/");
        }

        // Add wildcard pattern: /rec-portal/api/v1/**/public/**
        finalList.add("/" + prefix + "/" + version + "/**/public/**");

        this.publicPrefixes = finalList;
    }
}

