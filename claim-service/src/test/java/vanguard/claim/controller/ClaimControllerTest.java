package vanguard.claim.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import vanguard.claim.model.Claim;
import vanguard.claim.service.ClaimService;

class ClaimControllerTest {

	private MockMvc mockMvc;
	private ClaimService claimService;

	@BeforeEach
	void setUp() {
		claimService = mock(ClaimService.class);
		ClaimController controller = new ClaimController(claimService);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	@Test
	void testSubmitClaim_Success_Returns201() throws Exception {
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("2000.00"));
		claim.setStatus("VALIDATED");

		when(claimService.submitClaim(any(Claim.class), any()))
				.thenReturn(Map.of("status", "success", "message", "Claim validated", "claim", claim));

		mockMvc.perform(post("/claims")
				.header("Authorization", "Bearer tok")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"policyId\":1,\"claimAmount\":2000.00}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("success"));
	}

	@Test
	void testSubmitClaim_Rejected_Returns400() throws Exception {
		when(claimService.submitClaim(any(Claim.class), any()))
				.thenReturn(Map.of("status", "error", "message", "Claim amount exceeds coverage limit"));

		mockMvc.perform(post("/claims")
				.header("Authorization", "Bearer tok")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"policyId\":1,\"claimAmount\":50000.00}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"));
	}

	@Test
	void testGetAllClaims_Returns200() throws Exception {
		Claim c = new Claim();
		c.setClaimId(1L);
		when(claimService.getAllClaims()).thenReturn(List.of(c));

		mockMvc.perform(get("/claims"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].claimId").value(1));
	}

	@Test
	void testGetClaimById_Found_Returns200() throws Exception {
		Claim c = new Claim();
		c.setClaimId(1L);
		c.setStatus("VALIDATED");
		when(claimService.getClaimById(1L)).thenReturn(Optional.of(c));

		mockMvc.perform(get("/claims/1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.claimId").value(1))
				.andExpect(jsonPath("$.status").value("VALIDATED"));
	}

	@Test
	void testGetClaimById_NotFound_Returns404() throws Exception {
		when(claimService.getClaimById(99L)).thenReturn(Optional.empty());

		mockMvc.perform(get("/claims/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value("error"));
	}

	@Test
	void testApproveClaim_Success_Returns200() throws Exception {
		when(claimService.approveClaim(eq(1L), any()))
				.thenReturn(Map.of("status", "success", "message", "Claim approved"));

		mockMvc.perform(post("/claims/1/approve")
				.header("Authorization", "Bearer tok"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("success"));
	}

	@Test
	void testApproveClaim_NotFound_Returns404() throws Exception {
		when(claimService.approveClaim(eq(99L), any()))
				.thenReturn(Map.of("status", "error", "message", "Claim 99 not found"));

		mockMvc.perform(post("/claims/99/approve")
				.header("Authorization", "Bearer tok"))
				.andExpect(status().isNotFound());
	}

	@Test
	void testRejectClaim_Success_Returns200() throws Exception {
		when(claimService.rejectClaim(1L))
				.thenReturn(Map.of("status", "success", "message", "Claim rejected"));

		mockMvc.perform(post("/claims/1/reject"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("success"));
	}

	@Test
	void testRejectClaim_InvalidState_Returns400() throws Exception {
		when(claimService.rejectClaim(1L))
				.thenReturn(Map.of("status", "error", "message", "Cannot reject claim with status APPROVED"));

		mockMvc.perform(post("/claims/1/reject"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"));
	}

	@Test
	void testRejectClaim_NotFound_Returns404() throws Exception {
		when(claimService.rejectClaim(99L))
				.thenReturn(Map.of("status", "error", "message", "Claim 99 not found"));

		mockMvc.perform(post("/claims/99/reject"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value("error"));
	}
}
