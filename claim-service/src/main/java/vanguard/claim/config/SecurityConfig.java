package vanguard.claim.config;

import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import io.jsonwebtoken.Claims;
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

					.requestMatchers(HttpMethod.POST, "/claims")
					.hasAnyRole("POLICYHOLDER", "ADJUSTER", "ADMIN")

					.requestMatchers(HttpMethod.GET, "/claims/**")
					.authenticated()

					.anyRequest().authenticated()
			).oauth2ResourceServer(oauth -> oauth
					.jwt(jwt -> jwt.decoder(decoder()).jwtAuthenticationConverter(jwtAuthConverter()))
			);

		return http.build();
	}

	@Bean
	JwtDecoder decoder() {
		return token -> {
			Claims claims = jwtValidationService.validateToken(token);
			return new Jwt(
					token,
					claims.getIssuedAt().toInstant(),
					claims.getExpiration().toInstant(),
					Map.of("alg", "HS256"),
					claims
			);
		};
	}

	@Bean
	JwtAuthenticationConverter jwtAuthConverter() {
		JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
		authoritiesConverter.setAuthoritiesClaimName("role");
		authoritiesConverter.setAuthorityPrefix("ROLE_");

		JwtAuthenticationConverter authConverter = new JwtAuthenticationConverter();
		authConverter.setPrincipalClaimName("username");
		authConverter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);

		return authConverter;
	}
}
