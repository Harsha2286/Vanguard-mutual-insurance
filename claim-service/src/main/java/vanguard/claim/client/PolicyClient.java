package vanguard.claim.client;

import java.util.Map;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Claim -> Policy inter-service call. Uses the load-balanced logical name
 * "POLICY-SERVICE" (resolved through Eureka) rather than a hardcoded host,
 * and forwards the caller's bearer token so Policy Service's own JWT
 * filter accepts the request.
 */
@Component
public class PolicyClient {

	private static final String POLICY_SERVICE_URL = "http://POLICY-SERVICE/policies/{id}";

	private final RestTemplate restTemplate;

	public PolicyClient(RestTemplate restTemplate) {
		this.restTemplate = restTemplate;
	}

	@SuppressWarnings("unchecked")
	public Map<String, Object> getPolicy(Long policyId, String bearerToken) {
		HttpHeaders headers = new HttpHeaders();
		headers.set(HttpHeaders.AUTHORIZATION, bearerToken);
		HttpEntity<Void> request = new HttpEntity<>(headers);

		try {
			var response = restTemplate.exchange(
					POLICY_SERVICE_URL,
					HttpMethod.GET,
					request,
					Map.class,
					policyId
			);
			return (Map<String, Object>) response.getBody();
		} catch (Exception e) {
			return Map.of("status", "error", "message", "Policy Service unreachable: " + e.getMessage());
		}
	}
}
