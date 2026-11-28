package vanguard.auth.service;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Issues the HS256 JWTs that every other Vanguard Mutual microservice
 * trusts. The signing key (jwt.secret) MUST be identical across all
 * services or downstream token validation will fail.
 */
@Service
public class JwtService {

	@Value("${jwt.secret}")
	private String secret;

	@Value("${jwt.expiration-ms:86400000}")
	private long expirationMs;

	private SecretKey key() {
		return Keys.hmacShaKeyFor(secret.getBytes());
	}

	public String generateToken(String username, String role) {
		return generateToken(username, role, null);
	}

	public String generateToken(String username, String role, Long userId) {
		Map<String, Object> claims = new HashMap<>();
		claims.put("username", username);
		claims.put("role", role);
		if (userId != null) {
			claims.put("userId", userId);
		}

		return Jwts.builder()
				.claims(claims)
				.subject(username)
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + expirationMs))
				.signWith(key())
				.compact();
	}

	public Claims validateToken(String token) {
		return Jwts.parser()
				.verifyWith(key())
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}
}
