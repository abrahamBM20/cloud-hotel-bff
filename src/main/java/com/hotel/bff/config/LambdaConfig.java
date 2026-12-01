package com.hotel.bff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.lambda.LambdaClient;

@Configuration
public class LambdaConfig {

    @Bean
    public LambdaClient lambdaClient(@Value("${aws.region:us-east-1}") String region) {
        return LambdaClient.builder()
                .region(Region.of(region))
                .build();
    }
}
