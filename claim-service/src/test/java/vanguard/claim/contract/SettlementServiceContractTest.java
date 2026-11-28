package vanguard.claim.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import vanguard.claim.client.SettlementClient;

/**
 * Contract test verifying the inter-service API contract between
 * Claim Service (Consumer) and Settlement Service (Producer).
 */
class SettlementServiceContractTest {

	private RestTemplate restTemplate;
	private MockRestServiceServer mockServer;
	private SettlementClient settlementClient;

	@BeforeEach
	void setUp() {
		restTemplate = new RestTemplate();
		mockServer = MockRestServiceServer.bindTo(restTemplate).build();
		settlementClient = new SettlementClient(restTemplate);
	}

	@Test
	@DisplayName("Contract: Claim Service creates settlement with exact schema contract")
	void testSettlementServiceContract_CreateSettlementSuccess() {
		String responseJson = "{\"settlementId\":501,\"claimId\":10,\"approvedAmount\":7500.00,\"paymentStatus\":\"PENDING\"}";

		mockServer.expect(requestTo("http://SETTLEMENT-SERVICE/settlements"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", "Bearer adjuster-token"))
				.andExpect(content().json("{\"claimId\":10,\"approvedAmount\":7500.00}"))
				.andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

		Map<String, Object> settlement = settlementClient.createSettlement(10L, new BigDecimal("7500.00"), "Bearer adjuster-token");

		mockServer.verify();
		assertThat(settlement).isNotNull();
		assertThat(settlement.get("settlementId")).isEqualTo(501);
		assertThat(settlement.get("claimId")).isEqualTo(10);
		assertThat(Double.valueOf(settlement.get("approvedAmount").toString())).isEqualTo(7500.00);
		assertThat(settlement.get("paymentStatus")).isEqualTo("PENDING");
	}

	@Test
	@DisplayName("Contract: Settlement Service returns error contract when creation fails")
	void testSettlementServiceContract_CreationFailure() {
		String errorJson = "{\"status\":\"error\",\"message\":\"Claim amount invalid\"}";

		mockServer.expect(requestTo("http://SETTLEMENT-SERVICE/settlements"))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body(errorJson));

		Map<String, Object> settlement = settlementClient.createSettlement(10L, new BigDecimal("-100"), "Bearer token");

		mockServer.verify();
		assertThat(settlement).isNotNull();
		assertThat(settlement.get("status")).isEqualTo("error");
		assertThat(settlement.get("message").toString()).contains("400");
	}
}
