package vanguard.auth.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import vanguard.auth.service.JwtService;

/**
 * Contract test verifying the JWT Token Contract produced by Auth Service.
 * Every downstream resource server (Policy, Claim, Settlement) relies on
 * this token contract for authentication and RBAC.
 */
class JwtTokenContractTest {

	private static final String SHARED_SECRET = "VanguardMutualInsuranceSuperSecretSigningKey2026!";
	private JwtService jwtService;

	@BeforeEach
	void setUp() throws Exception {
		jwtService = new JwtService();
		setField(jwtService, "secret", SHARED_SECRET);
		setField(jwtService, "expirationMs", 3600000L);
	}

	private void setField(Object target, String fieldName, Object value) throws Exception {
		Field f = target.getClass().getDeclaredField(fieldName);
		f.setAccessible(true);
		f.set(target, value);
	}

	@Test
	@DisplayName("Contract: Token contains subject, username, and role claims with valid expiration")
	void testTokenContract_ClaimsStructure() {
		String token = jwtService.generateToken("adjuster_bob", "ADJUSTER");

		assertThat(token).isNotEmpty();
		assertThat(token.split("\\.")).hasSize(3); // Standard JWT header.payload.signature

		Claims claims = jwtService.validateToken(token);
		assertThat(claims.getSubject()).isEqualTo("adjuster_bob");
		assertThat(claims.get("username", String.class)).isEqualTo("adjuster_bob");
		assertThat(claims.get("role", String.class)).isEqualTo("ADJUSTER");
		assertThat(claims.getIssuedAt()).isBeforeOrEqualTo(new Date());
		assertThat(claims.getExpiration()).isAfter(new Date());
	}

	@Test
	@DisplayName("Contract: Tampered token or invalid signature is rejected")
	void testTokenContract_TamperedTokenRejected() {
		String token = jwtService.generateToken("alice", "POLICYHOLDER");
		String tamperedToken = token.substring(0, token.length() - 4) + "XXXX";

		assertThatThrownBy(() -> jwtService.validateToken(tamperedToken))
				.isInstanceOf(JwtException.class);
	}

	@Test
	@DisplayName("Contract: Tokens issued for all 3 RBAC roles conform to contract")
	void testTokenContract_AllRoles() {
		for (String role : new String[] { "ADMIN", "ADJUSTER", "POLICYHOLDER" }) {
			String token = jwtService.generateToken("user_" + role.toLowerCase(), role);
			Claims claims = jwtService.validateToken(token);

			assertThat(claims.get("role", String.class)).isEqualTo(role);
			assertThat(claims.getSubject()).isEqualTo("user_" + role.toLowerCase());
		}
	}
}
