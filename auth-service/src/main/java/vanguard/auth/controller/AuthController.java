package vanguard.auth.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vanguard.auth.service.AuthService;

@RestController
@RequestMapping("/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	// { "username": "...", "password": "...", "role": "POLICYHOLDER" | "ADJUSTER" | "ADMIN" }
	@PostMapping("/register")
	public ResponseEntity<?> register(@RequestBody(required = false) Map<String, Object> data) {
		if (data == null || data.get("username") == null || data.get("password") == null) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Username and password are required"));
		}

		String username = data.get("username").toString();
		String password = data.get("password").toString();
		if (username.isBlank() || password.isBlank()) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Username and password cannot be empty"));
		}

		String role = data.containsKey("role") && data.get("role") != null ? data.get("role").toString() : "POLICYHOLDER";
		Map<String, Object> result = authService.register(username, password, role);

		if ("error".equals(result.get("status"))) {
			return ResponseEntity.badRequest().body(result);
		}
		return ResponseEntity.status(HttpStatus.CREATED).body(result);
	}

	// { "username": "...", "password": "..." } -> { token, role }
	@PostMapping("/login")
	public ResponseEntity<?> login(@RequestBody(required = false) Map<String, Object> data) {
		if (data == null || data.get("username") == null || data.get("password") == null) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Username and password are required"));
		}

		String username = data.get("username").toString();
		String password = data.get("password").toString();
		if (username.isBlank() || password.isBlank()) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Username and password cannot be empty"));
		}

		Map<String, Object> result = authService.login(username, password);

		if ("error".equals(result.get("status"))) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(result);
		}
		return ResponseEntity.ok(result);
	}
}
