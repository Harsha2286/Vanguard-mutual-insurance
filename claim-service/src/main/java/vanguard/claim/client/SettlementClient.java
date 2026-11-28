package vanguard.claim.client;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Claim -> Settlement inter-service call, made once an adjuster approves
 * a validated claim. Also load-balanced via the "SETTLEMENT-SERVICE"
 * logical name.
 */
@Component
public class SettlementClient {

	private static final String SETTLEMENT_SERVICE_URL = "http://SETTLEMENT-SERVICE/settlements";

	private final RestTemplate restTemplate;

	public SettlementClient(RestTemplate restTemplate) {
		this.restTemplate = restTemplate;
	}

	@SuppressWarnings("unchecked")
	public Map<String, Object> createSettlement(Long claimId, BigDecimal approvedAmount, String bearerToken) {
		HttpHeaders headers = new HttpHeaders();
		headers.set(HttpHeaders.AUTHORIZATION, bearerToken);
		headers.setContentType(MediaType.APPLICATION_JSON);

		Map<String, Object> body = new HashMap<>();
		body.put("claimId", claimId);
		body.put("approvedAmount", approvedAmount);
		body.put("paymentStatus", "PENDING");

		HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

		try {
			var response = restTemplate.postForEntity(SETTLEMENT_SERVICE_URL, request, Map.class);
			return (Map<String, Object>) response.getBody();
		} catch (Exception e) {
			return Map.of("status", "error", "message", "Settlement Service unreachable: " + e.getMessage());
		}
	}
}
