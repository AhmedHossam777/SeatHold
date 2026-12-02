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
	public ResponseEntity<AuthDtos.Tokens> refresh(@RequestBody AuthDtos.Refresh refreshDto) {
		AuthDtos.Tokens tokens = authService.refresh(refreshDto);
		return response(tokens);
	}

	//TODO what does that cacheControl do?
	private ResponseEntity<AuthDtos.Tokens> response(AuthDtos.Tokens tokens) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens);
	}
}
