package com.example.seathold;

import com.example.seathold.booking.BookingProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

@Slf4j
@SpringBootApplication
@ConfigurationPropertiesScan
public class SeatHoldApplication {

	public static void main(String[] args) {
		SpringApplication.run(SeatHoldApplication.class, args);
	}

	@Bean
	ApplicationRunner reportPolicy(BookingProperties bookingProperties) {
		return args -> log.info("Seat hold duration is {}", bookingProperties.holdDuration());
	}
}
