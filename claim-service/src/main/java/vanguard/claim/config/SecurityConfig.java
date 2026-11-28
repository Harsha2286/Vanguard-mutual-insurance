package vanguard.claim.config;

import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletResponse;
import vanguard.claim.service.JwtValidationService;

@Configuration
public class SecurityConfig {

	private final JwtValidationService jwtValidationService;

	public SecurityConfig(JwtValidationService jwtValidationService) {
		this.jwtValidationService = jwtValidationService;
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http.csrf(csrf -> csrf.disable())
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(HttpMethod.POST, "/claims/*/approve", "/claims/*/reject")
					.hasAnyRole("ADMIN", "ADJUSTER")

					.requestMatchers(HttpMethod.PUT, "/claims/*/approve", "/claims/*/reject")
					.hasAnyRole("ADMIN", "ADJUSTER")

					.requestMatchers(HttpMethod.POST, "/claims")
					.hasAnyRole("POLICYHOLDER", "ADJUSTER", "ADMIN")

					.requestMatchers(HttpMethod.GET, "/claims/**")
					.authenticated()

					.anyRequest().authenticated()
			).oauth2ResourceServer(oauth -> oauth
					.jwt(jwt -> jwt.decoder(decoder()).jwtAuthenticationConverter(jwtAuthConverter()))
					.authenticationEntryPoint((request, response, authException) -> {
						response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
						response.setContentType(MediaType.APPLICATION_JSON_VALUE);
						response.getWriter().write("{\"status\":\"error\",\"message\":\"Unauthorized: " + authException.getMessage() + "\"}");
					})
					.accessDeniedHandler((request, response, accessDeniedException) -> {
						response.setStatus(HttpServletResponse.SC_FORBIDDEN);
						response.setContentType(MediaType.APPLICATION_JSON_VALUE);
						response.getWriter().write("{\"status\":\"error\",\"message\":\"Access Denied: Insufficient permissions\"}");
					})
			);

		return http.build();
	}

	@Bean
	JwtDecoder decoder() {
		return token -> {
			try {
				Claims claims = jwtValidationService.validateToken(token);
				return new Jwt(
						token,
						claims.getIssuedAt().toInstant(),
						claims.getExpiration().toInstant(),
						Map.of("alg", "HS256"),
						claims
				);
			} catch (ExpiredJwtException e) {
				throw new BadJwtException("JWT token has expired", e);
			} catch (JwtException | IllegalArgumentException e) {
				throw new BadJwtException("Invalid JWT token: " + e.getMessage(), e);
			}
		};
	}

	@Bean
	JwtAuthenticationConverter jwtAuthConverter() {
		JwtAuthenticationConverter authConverter = new JwtAuthenticationConverter();
		authConverter.setPrincipalClaimName("username");
		authConverter.setJwtGrantedAuthoritiesConverter(jwt -> {
			Object roleClaim = jwt.getClaim("role");
			if (roleClaim == null) return java.util.List.of();
			if (roleClaim instanceof java.util.Collection<?> col) {
				return col.stream()
						.map(r -> (org.springframework.security.core.GrantedAuthority)
								new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + r.toString()))
						.toList();
			}
			return java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + roleClaim.toString()));
		});
		return authConverter;
	}
}
