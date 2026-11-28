package vanguard.gateway.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.RestClient;

import vanguard.gateway.service.GatewayService;

/**
 * Contract test verifying the API Gateway's routing and load balancing contract.
 */
class GatewayRoutingContractTest {

	private DiscoveryClient discoveryClient;
	private RestClient.Builder restClientBuilder;
	private MockRestServiceServer mockServer;
	private GatewayService gatewayService;

	@BeforeEach
	void setUp() {
		discoveryClient = mock(DiscoveryClient.class);
		restClientBuilder = RestClient.builder();
		mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
		RestClient restClient = restClientBuilder.build();
		gatewayService = new GatewayService(discoveryClient, restClient);
	}

	@Test
	@DisplayName("Contract: Gateway route prefixes map to logical Eureka service names")
	void testRoutingContract_ServiceMappings() {
		assertThat(gatewayService.resolveServiceName("auth")).isEqualTo("AUTH-SERVICE");
		assertThat(gatewayService.resolveServiceName("policies")).isEqualTo("POLICY-SERVICE");
		assertThat(gatewayService.resolveServiceName("claims")).isEqualTo("CLAIM-SERVICE");
		assertThat(gatewayService.resolveServiceName("settlements")).isEqualTo("SETTLEMENT-SERVICE");
		assertThat(gatewayService.resolveServiceName("custom")).isEqualTo("CUSTOM");
	}

	@Test
	@DisplayName("Contract: Gateway enriches downstream response with load balancer tracking headers")
	void testRoutingContract_TrackingHeaders() {
		ServiceInstance instance = new DefaultServiceInstance("policy-1", "POLICY-SERVICE", "localhost", 8082, false);
		when(discoveryClient.getInstances("POLICY-SERVICE")).thenReturn(List.of(instance));

		mockServer.expect(MockRestRequestMatchers.requestTo("http://localhost:8082/policies/1"))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess("{\"policyId\":1}", MediaType.APPLICATION_JSON));

		ResponseEntity<String> response = gatewayService.forwardRequest(
				HttpMethod.GET, "policies", "/policies/1", null, null, null);

		mockServer.verify();
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getHeaders().getFirst("X-Forwarded-Instance")).isEqualTo("http://localhost:8082");
		assertThat(response.getHeaders().getFirst("X-Load-Balancer")).isEqualTo("RoundRobin");
	}

	@Test
	@DisplayName("Contract: Gateway returns 503 JSON contract when service is unregistered in Eureka")
	void testRoutingContract_ServiceUnavailableContract() {
		when(discoveryClient.getInstances("UNKNOWN-SERVICE")).thenReturn(Collections.emptyList());

		ResponseEntity<String> response = gatewayService.forwardRequest(
				HttpMethod.GET, "unknown-service", "/test", null, null, null);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(response.getBody()).contains("\"status\":\"error\"");
		assertThat(response.getBody()).contains("currently unavailable");
	}
}
