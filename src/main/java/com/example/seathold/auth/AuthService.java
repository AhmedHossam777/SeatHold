package com.example.seathold.auth;

import com.example.seathold.common.exception.AppException;
import com.example.seathold.common.exception.ErrorCode;
import com.example.seathold.common.exception.UnauthorizedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class AuthService {
	private final AccountRepository accounts;
	private final RefreshFamilyRepository refreshFamilyRepository;
	private final RefreshCredentialRepository credentials;
	private final PasswordEncoder passwords;
	private final JwtEncoder encoder;
	private final TransactionTemplate transactions;
	private final SecureRandom random = new SecureRandom();
	private final String dummyHash;

	public AuthService(AccountRepository accounts, RefreshFamilyRepository refreshFamilyRepository,
	                   RefreshCredentialRepository credentials, PasswordEncoder passwords,
	                   JwtEncoder encoder, TransactionTemplate transactions) {
		this.accounts = accounts;
		this.refreshFamilyRepository = refreshFamilyRepository;
		this.credentials = credentials;
		this.passwords = passwords;
		this.encoder = encoder;
		this.transactions = transactions;
		dummyHash = passwords.encode(UUID.randomUUID().toString());
	}

	private String email(String input) {
		return input.strip().toLowerCase(Locale.ROOT);
	}

	@Transactional
	public void register(AuthDtos.Register registerDto) {
		int inserted = accounts.register(email(registerDto.email()), passwords.encode(registerDto.password()));
		if (inserted == 0) throw new AppException(ErrorCode.DUPLICATE_RESOURCE, "Email already registered");
	}

	@Transactional
	public AuthDtos.Tokens login(AuthDtos.Login loginDto) {
		Optional<Account> account = accounts
						.findByEmail(email(loginDto.email()));
		boolean matches = passwords.matches(loginDto.password(),
						account.map(a -> a.passwordHash).orElse(dummyHash));

		if (account.isEmpty() || !matches)
			throw new UnauthorizedException("Invalid credentials");

		// add family every new login
		Instant now = Instant.now();
		RefreshFamily family = createFamily(account.get().id, now);

		return issue(account.get(), family.id, now);
	}

	public AuthDtos.Tokens refresh(AuthDtos.Refresh request) {
		String tokenDigest = digest(request.refreshToken());
		// we use Template transaction so that we can make the boundary of transaction on the rotate method, if we use
		// @transactional annotation, the error that we throw will make the transaction rollback, and we don't want that,
		// we want to commit and then throw exception
		Optional<AuthDtos.Tokens> tokens = transactions.execute(status -> rotate(tokenDigest));
		return tokens.orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
	}

	private Optional<AuthDtos.Tokens> rotate(String tokenDigest) {
		var family = credentials.familyFor(tokenDigest).flatMap(refreshFamilyRepository::lockFamily).orElse(null);
		Instant now = Instant.now();
		if (family == null || family.revoked || !family.expiresAt.isAfter(now)) {
			return Optional.empty();
		}

		var credential = credentials.findById(tokenDigest).orElse(null);
		if (credential == null) return Optional.empty();
		if (credential.consumed) {
			family.revoked = true;
			return Optional.empty();
		}

		var account = accounts.findById(family.accountId).orElse(null);
		if (account == null) return Optional.empty();
		credential.consumed = true;
		return Optional.of(issue(account, family.id, now));
	}

	private RefreshFamily createFamily(long accountId, Instant now) {
		RefreshFamily family = new RefreshFamily();
		family.accountId = accountId;
		family.expiresAt = now.plus(Duration.ofDays(7));
		refreshFamilyRepository.save(family);

		return family;
	}

	private AuthDtos.Tokens issue(Account account, long familyId, Instant now) {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		var credential = new RefreshCredential();
		credential.digest = digest(raw);
		credential.familyId = familyId;
		credentials.save(credential);
		return new AuthDtos.Tokens(AccessTokens.issue(encoder, account, now), raw, AccessTokens.SECONDS);
	}

	private String digest(String raw) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
			                                             .digest(raw.getBytes(StandardCharsets.US_ASCII)));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
