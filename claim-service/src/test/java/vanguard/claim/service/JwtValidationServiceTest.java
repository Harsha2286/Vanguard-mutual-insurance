package vanguard.claim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtValidationServiceTest {

	private JwtValidationService jwtValidationService;
	private final String secret = "VanguardMutualInsuranceSuperSecretSigningKey2026!";

	@BeforeEach
	void setUp() {
		jwtValidationService = new JwtValidationService();
		ReflectionTestUtils.setField(jwtValidationService, "secret", secret);
	}

	@Test
	void testValidateToken_Success() {
		var key = Keys.hmacShaKeyFor(secret.getBytes());
		String token = Jwts.builder()
				.subject("claimant")
				.claim("username", "claimant")
				.claim("role", "POLICYHOLDER")
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + 3600000))
				.signWith(key)
				.compact();

		Claims claims = jwtValidationService.validateToken(token);
		assertNotNull(claims);
		assertEquals("claimant", claims.getSubject());
		assertEquals("POLICYHOLDER", claims.get("role"));
	}

	@Test
	void testValidateToken_ExpiredToken_ThrowsExpiredJwtException() {
		var key = Keys.hmacShaKeyFor(secret.getBytes());
		String expiredToken = Jwts.builder()
				.subject("claimant")
				.claim("role", "POLICYHOLDER")
				.issuedAt(new Date(System.currentTimeMillis() - 10000))
				.expiration(new Date(System.currentTimeMillis() - 1000))
				.signWith(key)
				.compact();

		assertThrows(ExpiredJwtException.class, () -> jwtValidationService.validateToken(expiredToken));
	}

	@Test
	void testValidateToken_InvalidSignature_ThrowsException() {
		var wrongKey = Keys.hmacShaKeyFor("DifferentSecretSigningKeyMustBeAtLeast256BitsLong!".getBytes());
		String token = Jwts.builder()
				.subject("claimant")
				.claim("role", "POLICYHOLDER")
				.signWith(wrongKey)
				.compact();

		assertThrows(JwtException.class, () -> jwtValidationService.validateToken(token));
	}
}
