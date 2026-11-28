package com.example.backend.config;

import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ValidationConfig {
    @Bean
    ValidationConfigurationCustomizer horlogeValidation() {
        // Les horaires d'événements sont saisis à l'heure de Paris.
        return configuration -> configuration.clockProvider(() -> Clock.system(Horaires.PARIS));
    }
}
