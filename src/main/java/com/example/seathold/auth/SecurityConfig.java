package com.example.seathold.auth;

import com.example.seathold.common.exception.ErrorCode;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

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
	SecurityFilterChain chain(HttpSecurity httpSecurity, ObjectMapper mapper) throws Exception {
		// the next 5 lines you just tell spring how to read the role claim
		var roles = new JwtGrantedAuthoritiesConverter();
		roles.setAuthoritiesClaimName("role");
		roles.setAuthorityPrefix("ROLE_");
		var jwt = new JwtAuthenticationConverter();
		jwt.setJwtGrantedAuthoritiesConverter(roles);

		// this will run when spring can't figure who are you
		var bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
		AuthenticationEntryPoint unauthorized = (request, response, failure) -> {
			bearerEntryPoint.commence(request, response, failure);
			if (response.getStatus() == 400) {
				writeProblem(response, mapper, ErrorCode.VALIDATION_FAILED, "Invalid bearer request");
			} else {
				writeProblem(response, mapper, ErrorCode.UNAUTHORIZED, "Authentication required");
			}
		};

		//  runs When Spring knows exactly who you are, but your role isn't allowed
		var bearerDeniedHandler = new BearerTokenAccessDeniedHandler();
		AccessDeniedHandler forbidden = (request, response, failure) -> {
			bearerDeniedHandler.handle(request, response, failure);
			writeProblem(response, mapper, ErrorCode.FORBIDDEN, "Access denied");
		};

		return httpSecurity
						.csrf(c -> c.disable())
						.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
						.authorizeHttpRequests(a -> a
										.dispatcherTypeMatchers(DispatcherType.ERROR)
										.permitAll()
										.requestMatchers(HttpMethod.POST, "/auth/register", "/auth/login", "/auth/refresh")
										.permitAll()
										.requestMatchers(HttpMethod.GET, "/events/{eventId}/summary", "/events/{eventId}/seat-map")
										.permitAll()
										.requestMatchers(HttpMethod.POST, "/checkout").hasRole("CUSTOMER")
										.requestMatchers(HttpMethod.GET, "/venues", "/venues/**", "/events", "/events/**",
														"/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
										.permitAll()
										.requestMatchers("/venues", "/venues/**")
										.hasRole("ADMIN")
										.requestMatchers(HttpMethod.POST, "/events/{eventId}/holds")
										.hasRole("CUSTOMER")
										.requestMatchers("/events", "/events/**")
										.hasAnyRole("ADMIN", "ORGANIZER")
										.anyRequest()
										.denyAll()
						)
						.exceptionHandling(e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
						.oauth2ResourceServer(o -> o.authenticationEntryPoint(unauthorized)
						                            .accessDeniedHandler(forbidden).jwt(j -> j.jwtAuthenticationConverter(jwt)))
						.build();
	}

	private void writeProblem(HttpServletResponse response, ObjectMapper mapper, ErrorCode code,
	                          String detail) throws IOException {
		var problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
		problem.setProperty("code", code.name());
		response.setStatus(code.status().value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		mapper.writeValue(response.getOutputStream(), problem);
	}
}
