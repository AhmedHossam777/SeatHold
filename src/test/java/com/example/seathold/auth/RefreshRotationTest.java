package com.example.seathold.auth;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RefreshRotationTest {
	@Autowired AuthService auth;
	@Autowired JdbcTemplate jdbc;
	@Autowired org.springframework.security.crypto.password.PasswordEncoder passwords;

	@Test
	void replayRevokesTheReplacementAfterRotation() {
		String email = UUID.randomUUID() + "@example.test";
		String password = "refresh-test-password";
		long accountId = jdbc.queryForObject(
				"insert into app_account(email,password_hash,role) values (?,?,'CUSTOMER') returning id",
				Long.class, email, passwords.encode(password));
		try {
			String original = auth.login(new AuthDtos.Login(email, password)).refreshToken();
			String replacement = auth.refresh(new AuthDtos.Refresh(original)).refreshToken();
			assertNotEquals(original, replacement);
			assertUnauthorized(original);
			assertUnauthorized(replacement);
		} finally {
			jdbc.update("delete from refresh_credential where family_id in (select id from refresh_family where account_id = ?)", accountId);
			jdbc.update("delete from refresh_family where account_id = ?", accountId);
			jdbc.update("delete from app_account where id = ?", accountId);
		}
	}

	private void assertUnauthorized(String token) {
		var error = assertThrows(ResponseStatusException.class, () -> auth.refresh(new AuthDtos.Refresh(token)));
		assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
	}
}
