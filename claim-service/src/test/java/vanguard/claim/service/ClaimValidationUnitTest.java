package vanguard.claim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import vanguard.claim.client.PolicyClient;
import vanguard.claim.client.SettlementClient;
import vanguard.claim.model.Claim;
import vanguard.claim.repository.ClaimRepository;

@DisplayName("Claim Service - Comprehensive Unit & Validation Tests (AssertJ)")
class ClaimValidationUnitTest {

	private ClaimRepository claimRepository;
	private PolicyClient policyClient;
	private SettlementClient settlementClient;
	private ClaimService claimService;

	private static final String DUMMY_TOKEN = "Bearer test-token";

	@BeforeEach
	void setUp() {
		claimRepository = mock(ClaimRepository.class);
		policyClient = mock(PolicyClient.class);
		settlementClient = mock(SettlementClient.class);
		claimService = new ClaimService(claimRepository, policyClient, settlementClient);
	}

	@Test
	@DisplayName("Validation: Null claim payload throws IllegalArgumentException")
	void testSubmitClaim_NullPayload() {
		assertThatThrownBy(() -> claimService.submitClaim(null, DUMMY_TOKEN))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Claim payload cannot be null");
	}

	@Test
	@DisplayName("Validation: Missing policy ID throws IllegalArgumentException")
	void testSubmitClaim_MissingPolicyId() {
		Claim claim = new Claim();
		claim.setClaimAmount(new BigDecimal("100.00"));

		assertThatThrownBy(() -> claimService.submitClaim(claim, DUMMY_TOKEN))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Policy ID is required");
	}

	@Test
	@DisplayName("Validation: Null, zero, or negative claim amount throws IllegalArgumentException")
	void testSubmitClaim_InvalidAmounts() {
		Claim claimNull = new Claim();
		claimNull.setPolicyId(1L);
		assertThatThrownBy(() -> claimService.submitClaim(claimNull, DUMMY_TOKEN))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Claim amount must be greater than zero");

		Claim claimZero = new Claim();
		claimZero.setPolicyId(1L);
		claimZero.setClaimAmount(BigDecimal.ZERO);
		assertThatThrownBy(() -> claimService.submitClaim(claimZero, DUMMY_TOKEN))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Claim amount must be greater than zero");

		Claim claimNegative = new Claim();
		claimNegative.setPolicyId(1L);
		claimNegative.setClaimAmount(new BigDecimal("-50.00"));
		assertThatThrownBy(() -> claimService.submitClaim(claimNegative, DUMMY_TOKEN))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Claim amount must be greater than zero");
	}

	@Test
	@DisplayName("Validation: Claim amount within active coverage limit is marked VALIDATED")
	void testSubmitClaim_WithinCoverage_Validated() {
		Claim claim = new Claim();
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("3000.00"));

		when(policyClient.getPolicy(eq(1L), eq(DUMMY_TOKEN)))
				.thenReturn(Map.of("policyId", 1L, "policyStatus", "ACTIVE", "coverageAmount", "5000.00"));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, DUMMY_TOKEN);

		assertThat(result.get("status")).isEqualTo("success");
		assertThat(claim.getStatus()).isEqualTo("VALIDATED");
		verify(claimRepository).save(claim);
	}

	@Test
	@DisplayName("Validation Boundary: Claim amount exactly equal to coverage limit is VALIDATED")
	void testSubmitClaim_ExactCoverageBoundary_Validated() {
		Claim claim = new Claim();
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("5000.00"));

		when(policyClient.getPolicy(eq(1L), eq(DUMMY_TOKEN)))
				.thenReturn(Map.of("policyId", 1L, "policyStatus", "ACTIVE", "coverageAmount", "5000.00"));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, DUMMY_TOKEN);

		assertThat(result.get("status")).isEqualTo("success");
		assertThat(claim.getStatus()).isEqualTo("VALIDATED");
	}

	@Test
	@DisplayName("Validation Boundary: Claim amount exceeding coverage by 0.01 is REJECTED")
	void testSubmitClaim_ExceedsCoverage_Rejected() {
		Claim claim = new Claim();
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("5000.01"));

		when(policyClient.getPolicy(eq(1L), eq(DUMMY_TOKEN)))
				.thenReturn(Map.of("policyId", 1L, "policyStatus", "ACTIVE", "coverageAmount", "5000.00"));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, DUMMY_TOKEN);

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(result.get("message").toString()).contains("exceeds coverage limit");
		assertThat(claim.getStatus()).isEqualTo("REJECTED");
	}

	@Test
	@DisplayName("Validation: Claim on inactive or expired policy is REJECTED")
	void testSubmitClaim_InactivePolicy_Rejected() {
		Claim claim = new Claim();
		claim.setPolicyId(1L);
		claim.setClaimAmount(new BigDecimal("1000.00"));

		when(policyClient.getPolicy(eq(1L), eq(DUMMY_TOKEN)))
				.thenReturn(Map.of("policyId", 1L, "policyStatus", "CANCELLED", "coverageAmount", "5000.00"));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.submitClaim(claim, DUMMY_TOKEN);

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(result.get("message").toString()).contains("Policy is not ACTIVE");
		assertThat(claim.getStatus()).isEqualTo("REJECTED");
	}

	@Test
	@DisplayName("Approval Validation: Only VALIDATED claims can be approved")
	void testApproveClaim_NonValidatedFails() {
		Claim claim = new Claim();
		claim.setClaimId(5L);
		claim.setStatus("REJECTED");

		when(claimRepository.findById(5L)).thenReturn(Optional.of(claim));

		Map<String, Object> result = claimService.approveClaim(5L, DUMMY_TOKEN);

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(result.get("message").toString()).contains("Only VALIDATED claims can be approved");
		verify(settlementClient, never()).createSettlement(any(), any(), any());
	}

	@Test
	@DisplayName("Approval: Approving non-existent claim returns 404 not found")
	void testApproveClaim_NotFound() {
		when(claimRepository.findById(99L)).thenReturn(Optional.empty());

		Map<String, Object> result = claimService.approveClaim(99L, DUMMY_TOKEN);

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(result.get("message").toString()).contains("Claim 99 not found");
	}

	@Test
	@DisplayName("Approval: Validated claim successfully creates settlement and transitions to APPROVED")
	void testApproveClaim_Success() {
		Claim claim = new Claim();
		claim.setClaimId(10L);
		claim.setClaimAmount(new BigDecimal("4000.00"));
		claim.setStatus("VALIDATED");

		when(claimRepository.findById(10L)).thenReturn(Optional.of(claim));
		when(settlementClient.createSettlement(eq(10L), eq(new BigDecimal("4000.00")), eq(DUMMY_TOKEN)))
				.thenReturn(Map.of("settlementId", 200L, "paymentStatus", "PENDING"));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = claimService.approveClaim(10L, DUMMY_TOKEN);

		assertThat(result.get("status")).isEqualTo("success");
		assertThat(claim.getStatus()).isEqualTo("APPROVED");
		assertThat(result.get("settlement")).isNotNull();
	}
}
