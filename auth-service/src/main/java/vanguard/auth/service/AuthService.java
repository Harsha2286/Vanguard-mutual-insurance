package vanguard.auth.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import vanguard.auth.model.User;
import vanguard.auth.repository.UserRepository;

@Service
public class AuthService {

	private static final Set<String> ALLOWED_ROLES = Set.of("POLICYHOLDER", "ADJUSTER", "ADMIN");

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
	}

	/** Registers a new policyholder/adjuster/admin login. */
	public Map<String, Object> register(String username, String password, String role) {
		Map<String, Object> response = new HashMap<>();
		try {
			if (username == null || username.isBlank() || password == null || password.isBlank()) {
				throw new IllegalArgumentException("Username and password cannot be empty");
			}

			String trimmedUsername = username.trim();
			if (userRepository.existsByUsername(trimmedUsername)) {
				throw new IllegalStateException("Username already exists");
			}

			String normalizedRole = (role != null && !role.isBlank()) ? role.trim().toUpperCase() : "POLICYHOLDER";
			if (!ALLOWED_ROLES.contains(normalizedRole)) {
				throw new IllegalArgumentException("Invalid role. Allowed values: POLICYHOLDER, ADJUSTER, ADMIN");
			}

			User user = new User();
			user.setUsername(trimmedUsername);
			user.setPassword(passwordEncoder.encode(password));
			user.setRole(normalizedRole);
			User saved = userRepository.save(user);
			User persisted = saved != null ? saved : user;

			response.put("status", "success");
			response.put("message", "User registered successfully");
			response.put("username", persisted.getUsername());
			response.put("role", persisted.getRole());
			if (persisted.getId() != null) {
				response.put("userId", persisted.getId());
			}
		} catch (Exception e) {
			response.put("status", "error");
			response.put("message", e.getMessage());
		}
		return response;
	}

	/** Validates credentials and issues a JWT carrying username + role + userId. */
	public Map<String, Object> login(String username, String password) {
		Map<String, Object> response = new HashMap<>();
		try {
			if (username == null || username.isBlank() || password == null || password.isBlank()) {
				throw new IllegalArgumentException("Username and password cannot be empty");
			}

			User user = userRepository.findByUsername(username.trim());
			if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
				throw new IllegalStateException("Invalid credentials");
			}

			String token = user.getId() != null
					? jwtService.generateToken(user.getUsername(), user.getRole(), user.getId())
					: jwtService.generateToken(user.getUsername(), user.getRole());

			response.put("status", "success");
			response.put("token", token);
			response.put("role", user.getRole());
			response.put("username", user.getUsername());
			if (user.getId() != null) {
				response.put("userId", user.getId());
			}
		} catch (Exception e) {
			response.put("status", "error");
			response.put("message", e.getMessage());
		}
		return response;
	}
}
