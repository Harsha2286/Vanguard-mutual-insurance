package vanguard.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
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

class GatewayServiceTest {

	private DiscoveryClient discoveryClient;
	private RestClient.Builder restClientBuilder;
	private RestClient restClient;
	private MockRestServiceServer mockServer;
	private GatewayService gatewayService;

	@BeforeEach
	void setUp() {
		discoveryClient = mock(DiscoveryClient.class);
		restClientBuilder = RestClient.builder();
		mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
		restClient = restClientBuilder.build();
		gatewayService = new GatewayService(discoveryClient, restClient);
	}

	@Test
	void testResolveServiceName() {
		assertEquals("AUTH-SERVICE", gatewayService.resolveServiceName("auth"));
		assertEquals("POLICY-SERVICE", gatewayService.resolveServiceName("policies"));
		assertEquals("CLAIM-SERVICE", gatewayService.resolveServiceName("claims"));
		assertEquals("SETTLEMENT-SERVICE", gatewayService.resolveServiceName("settlements"));
		assertEquals("AUTH-SERVICE", gatewayService.resolveServiceName("AUTH"));
		assertEquals("CUSTOM-SERVICE", gatewayService.resolveServiceName("custom-service"));
	}

	@Test
	void testForwardRequest_ServiceUnavailable_WhenNoInstancesFound() {
		when(discoveryClient.getInstances("AUTH-SERVICE")).thenReturn(Collections.emptyList());

		ResponseEntity<String> response = gatewayService.forwardRequest(
				HttpMethod.POST, "auth", "/auth/login", null, null, "{\"username\":\"u\",\"password\":\"p\"}");

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
		assertTrue(response.getBody().contains("Service AUTH-SERVICE is currently unavailable"));
	}

	@Test
	void testForwardRequest_Success_WithHeadersAndBody() {
		ServiceInstance instance = new DefaultServiceInstance("auth-1", "AUTH-SERVICE", "localhost", 8081, false);
		when(discoveryClient.getInstances("AUTH-SERVICE")).thenReturn(List.of(instance));

		mockServer.expect(MockRestRequestMatchers.requestTo("http://localhost:8081/auth/login"))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.POST))
				.andExpect(MockRestRequestMatchers.header("Authorization", "Bearer test-token"))
				.andExpect(MockRestRequestMatchers.content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andRespond(MockRestResponseCreators.withSuccess("{\"token\":\"xyz\"}", MediaType.APPLICATION_JSON));

		ResponseEntity<String> response = gatewayService.forwardRequest(
				HttpMethod.POST, "auth", "/auth/login", null, "Bearer test-token", "{\"username\":\"admin\",\"password\":\"123\"}");

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("{\"token\":\"xyz\"}", response.getBody());
		mockServer.verify();
	}

	@Test
	void testForwardRequest_PreservesDownstreamErrorStatus() {
		ServiceInstance instance = new DefaultServiceInstance("auth-1", "AUTH-SERVICE", "localhost", 8081, false);
		when(discoveryClient.getInstances("AUTH-SERVICE")).thenReturn(List.of(instance));

		mockServer.expect(MockRestRequestMatchers.requestTo("http://localhost:8081/auth/login"))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.POST))
				.andRespond(MockRestResponseCreators.withUnauthorizedRequest()
						.body("{\"status\":\"error\",\"message\":\"Invalid credentials\"}")
						.contentType(MediaType.APPLICATION_JSON));

		ResponseEntity<String> response = gatewayService.forwardRequest(
				HttpMethod.POST, "auth", "/auth/login", null, null, "{\"username\":\"bad\",\"password\":\"bad\"}");

		assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
		assertTrue(response.getBody().contains("Invalid credentials"));
		mockServer.verify();
	}

	@Test
	void testForwardRequest_RoundRobinLoadBalancing() {
		ServiceInstance instance1 = new DefaultServiceInstance("policy-1", "POLICY-SERVICE", "10.0.0.1", 8082, false);
		ServiceInstance instance2 = new DefaultServiceInstance("policy-2", "POLICY-SERVICE", "10.0.0.2", 8082, false);
		when(discoveryClient.getInstances("POLICY-SERVICE")).thenReturn(List.of(instance1, instance2));

		mockServer.expect(MockRestRequestMatchers.requestTo("http://10.0.0.1:8082/policies/1"))
				.andRespond(MockRestResponseCreators.withSuccess("{\"policyId\":1}", MediaType.APPLICATION_JSON));
		mockServer.expect(MockRestRequestMatchers.requestTo("http://10.0.0.2:8082/policies/2"))
				.andRespond(MockRestResponseCreators.withSuccess("{\"policyId\":2}", MediaType.APPLICATION_JSON));

		ResponseEntity<String> res1 = gatewayService.forwardRequest(HttpMethod.GET, "policies", "/policies/1", null, null, null);
		ResponseEntity<String> res2 = gatewayService.forwardRequest(HttpMethod.GET, "policies", "/policies/2", null, null, null);

		assertEquals(HttpStatus.OK, res1.getStatusCode());
		assertEquals(HttpStatus.OK, res2.getStatusCode());
		mockServer.verify();
	}

	@Test
	void testForwardRequest_WithQueryParams() {
		ServiceInstance instance = new DefaultServiceInstance("claims-1", "CLAIM-SERVICE", "localhost", 8083, false);
		when(discoveryClient.getInstances("CLAIM-SERVICE")).thenReturn(List.of(instance));

		mockServer.expect(MockRestRequestMatchers.requestTo("http://localhost:8083/claims?status=VALIDATED"))
				.andRespond(MockRestResponseCreators.withSuccess("[]", MediaType.APPLICATION_JSON));

		ResponseEntity<String> response = gatewayService.forwardRequest(HttpMethod.GET, "claims", "/claims", "status=VALIDATED", null, null);
		assertEquals(HttpStatus.OK, response.getStatusCode());
		mockServer.verify();
	}
}
