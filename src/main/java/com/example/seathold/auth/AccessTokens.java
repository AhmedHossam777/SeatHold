package com.example.seathold.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;

@Configuration
public class AccessTokens {
	static final String ISSUER = "seatHold";
	static final long SECONDS = 300;

	static String issue(JwtEncoder jwtEncoder, Account account, Instant now) {
		var claims = JwtClaimsSet
						.builder()
						.issuer(ISSUER)
						.subject(account.id.toString())
						.issuedAt(now)
						.expiresAt(now.plusSeconds(SECONDS))
						.claim("role", account.role.name())
						.build();

		var header = JwsHeader.with(MacAlgorithm.HS256).build();
		return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	@Bean
	SecretKey signingKey(@Value("${SEATHOLD_JWT_KEY}") String encoded) {
		var key = Base64.getDecoder().decode(encoded);
		if (key.length != 32) throw new IllegalArgumentException("Expected a 32-byte JWT key");
		return new SecretKeySpec(key, "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder(SecretKey secretKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
	}

	@Bean
	JwtDecoder jwtDecoder(SecretKey secretKey) {
		var decoder = NimbusJwtDecoder.withSecretKey(secretKey).macAlgorithm(MacAlgorithm.HS256).build();
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
		return decoder;
	}
}
