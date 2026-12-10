package com.selimcagan.paymentsimulator;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "simulator")
public record SimulatorProperties(Duration slowDelay) {

    public SimulatorProperties {
        if (slowDelay == null || slowDelay.isNegative()) {
            throw new IllegalArgumentException("simulator.slow-delay sıfır ya da pozitif olmalı");
        }
    }
}
