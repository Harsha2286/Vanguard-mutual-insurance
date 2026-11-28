package vanguard.policy.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import vanguard.policy.model.Policy;
import vanguard.policy.service.PolicyService;

class PolicyControllerTest {

	private MockMvc mockMvc;
	private PolicyService policyService;

	@BeforeEach
	void setUp() {
		policyService = mock(PolicyService.class);
		PolicyController controller = new PolicyController(policyService);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	@Test
	void testCreatePolicy_Success_Returns201() throws Exception {
		Policy policy = new Policy();
		policy.setPolicyId(1L);
		policy.setUserId(5L);
		policy.setCoverageAmount(new BigDecimal("10000.00"));
		policy.setPolicyStatus("ACTIVE");

		when(policyService.addPolicy(any(Policy.class))).thenReturn(policy);

		mockMvc.perform(post("/policies")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"userId\":5,\"coverageAmount\":10000.00,\"policyStatus\":\"ACTIVE\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.policyId").value(1))
				.andExpect(jsonPath("$.userId").value(5))
				.andExpect(jsonPath("$.coverageAmount").value(10000.00))
				.andExpect(jsonPath("$.policyStatus").value("ACTIVE"));
	}

	@Test
	void testCreatePolicy_ValidationFailure_Returns400() throws Exception {
		when(policyService.addPolicy(any(Policy.class)))
				.thenThrow(new IllegalArgumentException("User ID is required"));

		mockMvc.perform(post("/policies")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"coverageAmount\":10000.00}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"))
				.andExpect(jsonPath("$.message").value("User ID is required"));
	}

	@Test
	void testGetAllPolicies_Returns200() throws Exception {
		Policy p = new Policy();
		p.setPolicyId(1L);
		when(policyService.getAllPolicies()).thenReturn(List.of(p));

		mockMvc.perform(get("/policies"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].policyId").value(1));
	}

	@Test
	void testGetPolicyById_Found_Returns200() throws Exception {
		Policy p = new Policy();
		p.setPolicyId(10L);
		p.setCoverageAmount(new BigDecimal("8000.00"));
		when(policyService.getPolicyById(10L)).thenReturn(Optional.of(p));

		mockMvc.perform(get("/policies/10"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.policyId").value(10))
				.andExpect(jsonPath("$.coverageAmount").value(8000.00));
	}

	@Test
	void testGetPolicyById_NotFound_Returns404() throws Exception {
		when(policyService.getPolicyById(99L)).thenReturn(Optional.empty());

		mockMvc.perform(get("/policies/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value("error"))
				.andExpect(jsonPath("$.message").value("Policy 99 not found"));
	}

	@Test
	void testUpdatePolicy_Success_Returns200() throws Exception {
		Policy updated = new Policy();
		updated.setPolicyId(1L);
		updated.setCoverageAmount(new BigDecimal("12000.00"));
		when(policyService.updatePolicy(eq(1L), any(Policy.class))).thenReturn(Optional.of(updated));

		mockMvc.perform(put("/policies/1")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"coverageAmount\":12000.00}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.coverageAmount").value(12000.00));
	}

	@Test
	void testUpdatePolicy_NotFound_Returns404() throws Exception {
		when(policyService.updatePolicy(eq(99L), any(Policy.class))).thenReturn(Optional.empty());

		mockMvc.perform(put("/policies/99")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"coverageAmount\":12000.00}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void testDeletePolicy_Success_Returns200() throws Exception {
		when(policyService.deletePolicy(1L)).thenReturn(true);

		mockMvc.perform(delete("/policies/1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("success"));
	}

	@Test
	void testDeletePolicy_NotFound_Returns404() throws Exception {
		when(policyService.deletePolicy(99L)).thenReturn(false);

		mockMvc.perform(delete("/policies/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value("error"));
	}
}
