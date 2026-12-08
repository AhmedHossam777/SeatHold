package com.example.seathold;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import com.example.seathold.booking.BookingProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@Slf4j
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class SeatHoldApplication {

	public static void main(String[] args) {
		SpringApplication.run(SeatHoldApplication.class, args);
	}

	@Bean
	ApplicationRunner reportPolicy(BookingProperties bookingProperties) {
		return args -> log.info("Seat hold duration is {}", bookingProperties.holdDuration());
	}
}
