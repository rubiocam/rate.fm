package com.rubiocam.rate_fm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RateFmApplication {

    public static void main(String[] args) {
        SpringApplication.run(RateFmApplication.class, args);
    }

}
