package com.example.seathold.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
	private final AuthService authService;

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public void register(@Valid @RequestBody AuthDtos.Register registerDto) {
		authService.register(registerDto);
	}

	@PostMapping("/login")
	public ResponseEntity<AuthDtos.Tokens> login(@Valid @RequestBody AuthDtos.Login loginDto) {
		AuthDtos.Tokens tokens = authService.login(loginDto);
		return response(tokens);
	}

	@PostMapping("/refresh")
	public ResponseEntity<AuthDtos.Tokens> refresh(@Valid @RequestBody AuthDtos.Refresh refreshDto) {
		AuthDtos.Tokens tokens = authService.refresh(refreshDto);
		return response(tokens);
	}

	private ResponseEntity<AuthDtos.Tokens> response(AuthDtos.Tokens tokens) {
		// this cache method tells the browser, any proxy, and any CDN between your server and the client not to save
		// a copy of the response anywhere, not in memory, not on disk, not in a shared cache.
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens);
	}
}
