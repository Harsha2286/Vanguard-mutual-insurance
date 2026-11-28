package vanguard.gateway.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import vanguard.gateway.service.GatewayService;

class GatewayControllerTest {

	private MockMvc mockMvc;
	private GatewayService gatewayService;

	@BeforeEach
	void setUp() {
		gatewayService = mock(GatewayService.class);
		GatewayController controller = new GatewayController(gatewayService);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	@Test
	void testRoute_AuthRegister() throws Exception {
		when(gatewayService.forwardRequest(
				eq(HttpMethod.POST),
				eq("auth"),
				eq("/auth/register"),
				any(),
				any(),
				any()))
				.thenReturn(ResponseEntity.status(HttpStatus.CREATED)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"status\":\"success\",\"message\":\"User registered successfully\"}"));

		mockMvc.perform(post("/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"john\",\"password\":\"secret\"}"))
				.andExpect(status().isCreated())
				.andExpect(content().json("{\"status\":\"success\",\"message\":\"User registered successfully\"}"));
	}

	@Test
	void testRoute_PoliciesGet() throws Exception {
		when(gatewayService.forwardRequest(
				eq(HttpMethod.GET),
				eq("policies"),
				eq("/policies/1"),
				any(),
				eq("Bearer my-token"),
				any()))
				.thenReturn(ResponseEntity.ok()
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"policyId\":1,\"coverageAmount\":5000}"));

		mockMvc.perform(get("/policies/1")
				.header("Authorization", "Bearer my-token"))
				.andExpect(status().isOk())
				.andExpect(content().json("{\"policyId\":1,\"coverageAmount\":5000}"));
	}

	@Test
	void testRoute_ClaimsApprove() throws Exception {
		when(gatewayService.forwardRequest(
				eq(HttpMethod.POST),
				eq("claims"),
				eq("/claims/1/approve"),
				any(),
				eq("Bearer adjuster-token"),
				any()))
				.thenReturn(ResponseEntity.ok()
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"status\":\"success\",\"message\":\"Claim approved\"}"));

		mockMvc.perform(post("/claims/1/approve")
				.header("Authorization", "Bearer adjuster-token"))
				.andExpect(status().isOk())
				.andExpect(content().json("{\"status\":\"success\",\"message\":\"Claim approved\"}"));
	}

	@Test
	void testRoute_ServiceUnavailable_Returns503() throws Exception {
		when(gatewayService.forwardRequest(any(), any(), any(), any(), any(), any()))
				.thenReturn(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
						.contentType(MediaType.APPLICATION_JSON)
						.body("{\"status\":\"error\",\"message\":\"Service is unavailable\"}"));

		mockMvc.perform(get("/policies"))
				.andExpect(status().isServiceUnavailable());
	}
}
