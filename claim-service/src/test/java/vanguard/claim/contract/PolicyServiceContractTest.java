package vanguard.claim.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import vanguard.claim.client.PolicyClient;

/**
 * Contract test verifying the inter-service API contract between
 * Claim Service (Consumer) and Policy Service (Producer).
 */
class PolicyServiceContractTest {

	private RestTemplate restTemplate;
	private MockRestServiceServer mockServer;
	private PolicyClient policyClient;

	@BeforeEach
	void setUp() {
		restTemplate = new RestTemplate();
		mockServer = MockRestServiceServer.bindTo(restTemplate).build();
		policyClient = new PolicyClient(restTemplate);
	}

	@Test
	@DisplayName("Contract: Policy Service returns valid active policy contract")
	void testPolicyServiceContract_ActivePolicy() {
		String responseJson = "{\"policyId\":101,\"userId\":42,\"coverageAmount\":25000.00,\"policyStatus\":\"ACTIVE\"}";

		mockServer.expect(requestTo("http://POLICY-SERVICE/policies/101"))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("Authorization", "Bearer valid-token"))
				.andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

		Map<String, Object> policy = policyClient.getPolicy(101L, "Bearer valid-token");

		mockServer.verify();
		assertThat(policy).isNotNull();
		assertThat(policy.get("policyId")).isEqualTo(101);
		assertThat(policy.get("userId")).isEqualTo(42);
		assertThat(policy.get("policyStatus")).isEqualTo("ACTIVE");
		assertThat(Double.valueOf(policy.get("coverageAmount").toString())).isEqualTo(25000.00);
	}

	@Test
	@DisplayName("Contract: Policy Service returns 404 when policy does not exist")
	void testPolicyServiceContract_PolicyNotFound() {
		String errorJson = "{\"status\":\"error\",\"message\":\"Policy 999 not found\"}";

		mockServer.expect(requestTo("http://POLICY-SERVICE/policies/999"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body(errorJson));

		Map<String, Object> policy = policyClient.getPolicy(999L, "Bearer valid-token");

		mockServer.verify();
		assertThat(policy).isNotNull();
		assertThat(policy.get("status")).isEqualTo("error");
		assertThat(policy.get("message").toString()).contains("404");
	}

	@Test
	@DisplayName("Contract: Policy Service returns cancelled/expired policy contract")
	void testPolicyServiceContract_InactivePolicy() {
		String responseJson = "{\"policyId\":102,\"userId\":42,\"coverageAmount\":10000.00,\"policyStatus\":\"EXPIRED\"}";

		mockServer.expect(requestTo("http://POLICY-SERVICE/policies/102"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

		Map<String, Object> policy = policyClient.getPolicy(102L, "Bearer valid-token");

		mockServer.verify();
		assertThat(policy).isNotNull();
		assertThat(policy.get("policyStatus")).isEqualTo("EXPIRED");
	}
}
