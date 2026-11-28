package vanguard.claim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import vanguard.claim.client.PolicyClient;
import vanguard.claim.client.SettlementClient;
import vanguard.claim.model.Claim;
import vanguard.claim.repository.ClaimRepository;

class ClaimServiceTest {

	private ClaimRepository claimRepository;
	private PolicyClient policyClient;
	private SettlementClient settlementClient;
	private ClaimService claimService;

	@BeforeEach
	void setUp() {
		claimRepository = mock(ClaimRepository.class);
		policyClient = mock(PolicyClient.class);
		settlementClient = mock(SettlementClient.class);
		claimService = new ClaimService(claimRepository, policyClient, settlementClient);
	}

	@Test
	void testSubmitClaim_Success_Validated() {
		Claim claim = new Claim();
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("3000.00"));

		when(policyClient.getPolicy(eq(1L), any())).thenReturn(Map.of(
				"policyId", 1L,
				"policyStatus", "ACTIVE",
				"coverageAmount", "10000.00"
		));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, "Bearer tok");
		assertEquals("success", result.get("status"));
		assertEquals("VALIDATED", claim.getStatus());
		verify(claimRepository).save(claim);
	}

	@Test
	void testSubmitClaim_Rejected_ExceedsCoverage() {
		Claim claim = new Claim();
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("15000.00"));

		when(policyClient.getPolicy(eq(1L), any())).thenReturn(Map.of(
				"policyId", 1L,
				"policyStatus", "ACTIVE",
				"coverageAmount", "10000.00"
		));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertEquals("REJECTED", claim.getStatus());
		assertTrue(result.get("message").toString().contains("exceeds coverage limit"));
	}

	@Test
	void testSubmitClaim_Rejected_PolicyNotActive() {
		Claim claim = new Claim();
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("2000.00"));

		when(policyClient.getPolicy(eq(1L), any())).thenReturn(Map.of(
				"policyId", 1L,
				"policyStatus", "CANCELLED",
				"coverageAmount", "10000.00"
		));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertEquals("REJECTED", claim.getStatus());
		assertTrue(result.get("message").toString().contains("Policy is not ACTIVE"));
	}

	@Test
	void testSubmitClaim_Rejected_PolicyServiceUnreachable() {
		Claim claim = new Claim();
		claim.setPolicyId(999L);
		claim.setClaimAmount(new BigDecimal("1000.00"));

		when(policyClient.getPolicy(eq(999L), any())).thenReturn(Map.of(
				"status", "error",
				"message", "Connection refused"
		));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertEquals("REJECTED", claim.getStatus());
	}

	@Test
	void testSubmitClaim_ValidationThrowsOnNullFields() {
		assertThrows(IllegalArgumentException.class, () -> claimService.submitClaim(null, "Bearer tok"));

		Claim noPolicy = new Claim();
		noPolicy.setClaimAmount(new BigDecimal("100.00"));
		assertThrows(IllegalArgumentException.class, () -> claimService.submitClaim(noPolicy, "Bearer tok"));

		Claim negativeAmt = new Claim();
		negativeAmt.setPolicyId(1L);
		negativeAmt.setClaimAmount(new BigDecimal("-50.00"));
		assertThrows(IllegalArgumentException.class, () -> claimService.submitClaim(negativeAmt, "Bearer tok"));
	}

	@Test
	void testApproveClaim_Success() {
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setStatus("VALIDATED");
		claim.setClaimAmount(new BigDecimal("4000.00"));

		when(claimRepository.findById(1L)).thenReturn(Optional.of(claim));
		when(settlementClient.createSettlement(eq(1L), eq(new BigDecimal("4000.00")), any()))
				.thenReturn(Map.of("settlementId", 101L, "paymentStatus", "PENDING"));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.approveClaim(1L, "Bearer tok");
		assertEquals("success", result.get("status"));
		assertEquals("APPROVED", claim.getStatus());
		assertNotNull(result.get("settlement"));
	}

	@Test
	void testApproveClaim_ClaimNotValidated_Fails() {
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setStatus("SUBMITTED");

		when(claimRepository.findById(1L)).thenReturn(Optional.of(claim));

		Map<String, Object> result = claimService.approveClaim(1L, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("Only VALIDATED claims can be approved"));
	}

	@Test
	void testApproveClaim_SettlementServiceFails() {
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setStatus("VALIDATED");
		claim.setClaimAmount(new BigDecimal("4000.00"));

		when(claimRepository.findById(1L)).thenReturn(Optional.of(claim));
		when(settlementClient.createSettlement(any(), any(), any()))
				.thenReturn(Map.of("status", "error", "message", "Settlement service timeout"));

		Map<String, Object> result = claimService.approveClaim(1L, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("Settlement creation failed"));
	}

	@Test
	void testApproveClaim_NotFound() {
		when(claimRepository.findById(99L)).thenReturn(Optional.empty());

		Map<String, Object> result = claimService.approveClaim(99L, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("not found"));
	}

	@Test
	void testRejectClaim_Success() {
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setStatus("SUBMITTED");

		when(claimRepository.findById(1L)).thenReturn(Optional.of(claim));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.rejectClaim(1L);
		assertEquals("success", result.get("status"));
		assertEquals("REJECTED", claim.getStatus());
	}

	@Test
	void testRejectClaim_NotFound() {
		when(claimRepository.findById(99L)).thenReturn(Optional.empty());

		Map<String, Object> result = claimService.rejectClaim(99L);
		assertEquals("error", result.get("status"));
	}

	@Test
	void testGetAllClaimsAndGetById() {
		Claim c = new Claim();
		c.setClaimId(1L);

		when(claimRepository.findAll()).thenReturn(List.of(c));
		when(claimRepository.findById(1L)).thenReturn(Optional.of(c));
		when(claimRepository.findById(2L)).thenReturn(Optional.empty());

		assertEquals(1, claimService.getAllClaims().size());
		assertTrue(claimService.getClaimById(1L).isPresent());
		assertTrue(claimService.getClaimById(2L).isEmpty());
	}

	@Test
	void testSubmitClaim_Rejected_ExceedsRemainingCumulativeCoverage() {
		Claim existingApproved = new Claim();
		existingApproved.setClaimId(1L);
		existingApproved.setPolicyId(1L);
		existingApproved.setClaimAmount(new BigDecimal("7000.00"));
		existingApproved.setStatus("APPROVED");

		Claim secondClaim = new Claim();
		secondClaim.setPolicyId(1L);
		secondClaim.setClaimAmount(new BigDecimal("4000.00"));

		when(policyClient.getPolicy(eq(1L), any())).thenReturn(Map.of(
				"policyId", 1L,
				"policyStatus", "ACTIVE",
				"coverageAmount", "10000.00"
		));
		when(claimRepository.findByPolicyId(1L)).thenReturn(List.of(existingApproved));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(secondClaim, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertEquals("REJECTED", secondClaim.getStatus());
		assertTrue(result.get("message").toString().contains("exceeds coverage limit"));
	}

	@Test
	void testApproveClaim_PolicyNoLongerActive_Fails() {
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setPolicyId(5L);
		claim.setStatus("VALIDATED");
		claim.setClaimAmount(new BigDecimal("2000.00"));

		when(claimRepository.findById(1L)).thenReturn(Optional.of(claim));
		when(policyClient.getPolicy(eq(5L), any())).thenReturn(Map.of(
				"policyId", 5L,
				"policyStatus", "CANCELLED",
				"coverageAmount", "10000.00"
		));

		Map<String, Object> result = claimService.approveClaim(1L, "Bearer tok");
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("no longer ACTIVE"));
		assertEquals("VALIDATED", claim.getStatus());
	}

	@Test
	void testRejectClaim_AlreadyApproved_ReturnsError() {
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setStatus("APPROVED");

		when(claimRepository.findById(1L)).thenReturn(Optional.of(claim));

		Map<String, Object> result = claimService.rejectClaim(1L);
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("Cannot reject claim"));
		assertEquals("APPROVED", claim.getStatus());
	}
}
