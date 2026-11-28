package vanguard.settlement.service;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtValidationService {

	@Value("${jwt.secret}")
	private String secret;

	private SecretKey key() {
		return Keys.hmacShaKeyFor(secret.getBytes());
	}

	public Claims validateToken(String token) {
		return Jwts.parser()
				.verifyWith(key())
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}
}
