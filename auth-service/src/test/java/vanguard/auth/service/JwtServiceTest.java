package vanguard.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

class JwtServiceTest {

	private JwtService jwtService;
	private final String secret = "VanguardMutualInsuranceSuperSecretSigningKey2026!";

	@BeforeEach
	void setUp() {
		jwtService = new JwtService();
		ReflectionTestUtils.setField(jwtService, "secret", secret);
		ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);
	}

	@Test
	void testGenerateAndValidateToken_Success() {
		String token = jwtService.generateToken("adjuster1", "ADJUSTER");
		assertNotNull(token);
		assertTrue(token.length() > 20);

		Claims claims = jwtService.validateToken(token);
		assertEquals("adjuster1", claims.getSubject());
		assertEquals("adjuster1", claims.get("username"));
		assertEquals("ADJUSTER", claims.get("role"));
		assertNotNull(claims.getIssuedAt());
		assertNotNull(claims.getExpiration());
	}

	@Test
	void testValidateToken_TamperedToken_ThrowsException() {
		String token = jwtService.generateToken("user1", "POLICYHOLDER");
		String tampered = token.substring(0, token.length() - 5) + "ABCDE";

		assertThrows(JwtException.class, () -> jwtService.validateToken(tampered));
	}

	@Test
	void testValidateToken_ExpiredToken_ThrowsExpiredJwtException() {
		ReflectionTestUtils.setField(jwtService, "expirationMs", -5000L); // expired 5 seconds ago
		String token = jwtService.generateToken("expiredUser", "POLICYHOLDER");

		assertThrows(ExpiredJwtException.class, () -> jwtService.validateToken(token));
	}

	@Test
	void testGenerateAndValidateToken_WithUserId() {
		String token = jwtService.generateToken("holder1", "POLICYHOLDER", 7L);
		Claims claims = jwtService.validateToken(token);
		assertEquals("holder1", claims.get("username"));
		assertEquals("POLICYHOLDER", claims.get("role"));
		assertEquals(7, ((Number) claims.get("userId")).intValue());
	}
}
