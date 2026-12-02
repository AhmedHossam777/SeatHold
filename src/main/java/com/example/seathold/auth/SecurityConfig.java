package com.example.seathold.auth;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
	@Bean
	PasswordEncoder encoder() {
		return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
	}

	@Bean
	SecurityFilterChain chain(HttpSecurity httpSecurity) throws Exception {
		var roles = new JwtGrantedAuthoritiesConverter();
		roles.setAuthoritiesClaimName("role");
		roles.setAuthorityPrefix("ROLE_");

		var jwt = new JwtAuthenticationConverter();
		jwt.setJwtGrantedAuthoritiesConverter(roles);

		return httpSecurity
						.csrf(c -> c.disable())
						.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
						.authorizeHttpRequests(a -> a
										.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
										.requestMatchers(HttpMethod.POST, "/auth/register", "/auth/login", "/auth/refresh").permitAll()
										.requestMatchers(HttpMethod.GET, "/venues", "/venues/**", "/events", "/events/**",
														"/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
										.requestMatchers("/venues", "/venues/**").hasRole("ADMIN")
										.requestMatchers("/events", "/events/**").hasAnyRole("ADMIN", "ORGANIZER")
										.anyRequest().denyAll()
						)
						.oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwt)))
						.build();
	}
}
