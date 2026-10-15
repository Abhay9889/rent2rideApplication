package com.renteridee;

import com.renteridee.config.AppProperties;
import com.renteridee.config.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({JwtProperties.class, AppProperties.class})
public class RenteRideeApplication {

    public static void main(String[] args) {
        SpringApplication.run(RenteRideeApplication.class, args);
    }
}
