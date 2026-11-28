package vanguard.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import vanguard.auth.model.User;
import vanguard.auth.repository.UserRepository;

@DisplayName("Auth Service - Comprehensive Unit & Validation Tests (AssertJ)")
class AuthValidationUnitTest {

	private UserRepository userRepository;
	private PasswordEncoder passwordEncoder;
	private JwtService jwtService;
	private AuthService authService;

	@BeforeEach
	void setUp() {
		userRepository = mock(UserRepository.class);
		passwordEncoder = mock(PasswordEncoder.class);
		jwtService = mock(JwtService.class);
		authService = new AuthService(userRepository, passwordEncoder, jwtService);
	}

	@Test
	@DisplayName("Validation: Empty or blank username/password rejected during registration")
	void testRegister_EmptyCredentialsRejected() {
		Map<String, Object> res1 = authService.register("", "pass", "ADMIN");
		assertThat(res1.get("status")).isEqualTo("error");
		assertThat(res1.get("message").toString()).contains("cannot be empty");

		Map<String, Object> res2 = authService.register("user", "   ", "ADMIN");
		assertThat(res2.get("status")).isEqualTo("error");
		assertThat(res2.get("message").toString()).contains("cannot be empty");
	}

	@Test
	@DisplayName("Validation: Duplicate username registration is rejected")
	void testRegister_DuplicateUsername() {
		when(userRepository.existsByUsername("alice")).thenReturn(true);

		Map<String, Object> result = authService.register("alice", "pass123", "POLICYHOLDER");

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(result.get("message").toString()).contains("Username already exists");
	}

	@Test
	@DisplayName("Role Normalization: Missing role defaults to POLICYHOLDER, valid roles trimmed & uppercased")
	void testRegister_RoleNormalization() {
		when(userRepository.existsByUsername(any())).thenReturn(false);
		when(passwordEncoder.encode(any())).thenReturn("encoded");

		Map<String, Object> resDefault = authService.register("bob", "secret", null);
		assertThat(resDefault.get("role")).isEqualTo("POLICYHOLDER");

		Map<String, Object> resAdjuster = authService.register("charlie", "secret", " adjuster  ");
		assertThat(resAdjuster.get("role")).isEqualTo("ADJUSTER");
	}

	@Test
	@DisplayName("Login: Invalid username or password returns error")
	void testLogin_InvalidCredentials() {
		when(userRepository.findByUsername("alice")).thenReturn(null);
		Map<String, Object> resNoUser = authService.login("alice", "wrong");
		assertThat(resNoUser.get("status")).isEqualTo("error");
		assertThat(resNoUser.get("message").toString()).contains("Invalid credentials");

		User user = new User();
		user.setUsername("bob");
		user.setPassword("encoded-pass");
		when(userRepository.findByUsername("bob")).thenReturn(user);
		when(passwordEncoder.matches("wrong", "encoded-pass")).thenReturn(false);

		Map<String, Object> resBadPass = authService.login("bob", "wrong");
		assertThat(resBadPass.get("status")).isEqualTo("error");
		assertThat(resBadPass.get("message").toString()).contains("Invalid credentials");
	}

	@Test
	@DisplayName("Login: Valid credentials issue JWT token and return correct role")
	void testLogin_Success() {
		User user = new User();
		user.setUsername("admin");
		user.setPassword("hashed");
		user.setRole("ADMIN");

		when(userRepository.findByUsername("admin")).thenReturn(user);
		when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);
		when(jwtService.generateToken("admin", "ADMIN")).thenReturn("mock-jwt-token");

		Map<String, Object> result = authService.login("admin", "secret");

		assertThat(result.get("status")).isEqualTo("success");
		assertThat(result.get("token")).isEqualTo("mock-jwt-token");
		assertThat(result.get("role")).isEqualTo("ADMIN");
	}
}
