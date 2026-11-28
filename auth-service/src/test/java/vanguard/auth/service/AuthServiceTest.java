package vanguard.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import vanguard.auth.model.User;
import vanguard.auth.repository.UserRepository;

class AuthServiceTest {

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
	void testRegister_Success() {
		when(userRepository.existsByUsername("alice")).thenReturn(false);
		when(passwordEncoder.encode("secret")).thenReturn("hashed-secret");

		Map<String, Object> result = authService.register("alice", "secret", "policyholder");

		assertEquals("success", result.get("status"));
		assertEquals("User registered successfully", result.get("message"));
		assertEquals("alice", result.get("username"));
		assertEquals("POLICYHOLDER", result.get("role"));
		verify(userRepository).save(any(User.class));
	}

	@Test
	void testRegister_DuplicateUsername() {
		when(userRepository.existsByUsername("alice")).thenReturn(true);

		Map<String, Object> result = authService.register("alice", "secret", "POLICYHOLDER");

		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("already exists"));
	}

	@Test
	void testRegister_EmptyInputs() {
		Map<String, Object> result1 = authService.register("", "pass", "ADMIN");
		assertEquals("error", result1.get("status"));

		Map<String, Object> result2 = authService.register("admin", "", "ADMIN");
		assertEquals("error", result2.get("status"));

		Map<String, Object> result3 = authService.register(null, null, null);
		assertEquals("error", result3.get("status"));
	}

	@Test
	void testLogin_Success() {
		User user = new User();
		user.setUsername("bob");
		user.setPassword("encodedPassword");
		user.setRole("ADJUSTER");

		when(userRepository.findByUsername("bob")).thenReturn(user);
		when(passwordEncoder.matches("rawPass", "encodedPassword")).thenReturn(true);
		when(jwtService.generateToken("bob", "ADJUSTER")).thenReturn("mock-jwt-token");

		Map<String, Object> result = authService.login("bob", "rawPass");

		assertEquals("success", result.get("status"));
		assertEquals("mock-jwt-token", result.get("token"));
		assertEquals("ADJUSTER", result.get("role"));
		assertEquals("bob", result.get("username"));
	}

	@Test
	void testLogin_InvalidPassword() {
		User user = new User();
		user.setUsername("bob");
		user.setPassword("encodedPassword");

		when(userRepository.findByUsername("bob")).thenReturn(user);
		when(passwordEncoder.matches("wrongPass", "encodedPassword")).thenReturn(false);

		Map<String, Object> result = authService.login("bob", "wrongPass");

		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("Invalid credentials"));
	}

	@Test
	void testLogin_UserNotFound() {
		when(userRepository.findByUsername("nonexistent")).thenReturn(null);

		Map<String, Object> result = authService.login("nonexistent", "pass");

		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("Invalid credentials"));
	}

	@Test
	void testLogin_EmptyInputs() {
		Map<String, Object> result = authService.login("   ", "pass");
		assertEquals("error", result.get("status"));
	}

	@Test
	void testRegister_InvalidRole_Rejected() {
		when(userRepository.existsByUsername("dave")).thenReturn(false);

		Map<String, Object> result = authService.register("dave", "secret", "SUPERUSER");
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("Invalid role"));
	}

	@Test
	void testRegister_TrimsUsernameBeforeDuplicateCheck() {
		when(userRepository.existsByUsername("alice")).thenReturn(true);

		Map<String, Object> result = authService.register("  alice  ", "secret", "POLICYHOLDER");
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("already exists"));
	}

	@Test
	void testLogin_IncludesUserIdInResponseAndToken() {
		User user = new User();
		user.setId(42L);
		user.setUsername("holder42");
		user.setPassword("encodedPassword");
		user.setRole("POLICYHOLDER");

		when(userRepository.findByUsername("holder42")).thenReturn(user);
		when(passwordEncoder.matches("rawPass", "encodedPassword")).thenReturn(true);
		when(jwtService.generateToken("holder42", "POLICYHOLDER", 42L)).thenReturn("token-with-id");

		Map<String, Object> result = authService.login("holder42", "rawPass");

		assertEquals("success", result.get("status"));
		assertEquals("token-with-id", result.get("token"));
		assertEquals(42L, result.get("userId"));
	}
}
