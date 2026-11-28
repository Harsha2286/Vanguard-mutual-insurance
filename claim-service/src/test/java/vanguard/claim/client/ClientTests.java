package vanguard.claim.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

class ClientTests {

	private RestTemplate restTemplate;
	private PolicyClient policyClient;
	private SettlementClient settlementClient;

	@BeforeEach
	void setUp() {
		restTemplate = mock(RestTemplate.class);
		policyClient = new PolicyClient(restTemplate);
		settlementClient = new SettlementClient(restTemplate);
	}

	@Test
	void testPolicyClient_Success() {
		when(restTemplate.exchange(
				eq("http://POLICY-SERVICE/policies/{id}"),
				eq(HttpMethod.GET),
				any(),
				eq(Map.class),
				eq(1L)))
				.thenReturn(ResponseEntity.ok(Map.of("policyId", 1L, "policyStatus", "ACTIVE", "coverageAmount", "5000")));

		Map<String, Object> result = policyClient.getPolicy(1L, "Bearer tok");
		assertEquals("ACTIVE", result.get("policyStatus"));
	}

	@Test
	void testPolicyClient_HandlesException() {
		when(restTemplate.exchange(any(String.class), any(HttpMethod.class), any(), eq(Map.class), any(Object.class)))
				.thenThrow(new RestClientException("Connection refused"));

		Map<String, Object> result = policyClient.getPolicy(1L, "Bearer tok");
		assertEquals("error", result.get("status"));
	}

	@Test
	void testSettlementClient_Success() {
		when(restTemplate.postForEntity(
				eq("http://SETTLEMENT-SERVICE/settlements"),
				any(),
				eq(Map.class)))
				.thenReturn(ResponseEntity.ok(Map.of("settlementId", 100L, "paymentStatus", "PENDING")));

		Map<String, Object> result = settlementClient.createSettlement(1L, new BigDecimal("4000"), "Bearer tok");
		assertEquals("PENDING", result.get("paymentStatus"));
	}

	@Test
	void testSettlementClient_HandlesException() {
		when(restTemplate.postForEntity(any(), any(), eq(Map.class)))
				.thenThrow(new RestClientException("Settlement down"));

		Map<String, Object> result = settlementClient.createSettlement(1L, new BigDecimal("4000"), "Bearer tok");
		assertEquals("error", result.get("status"));
	}
}
