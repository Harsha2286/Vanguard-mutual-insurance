package vanguard.claim.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Date;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import vanguard.claim.client.PolicyClient;
import vanguard.claim.client.SettlementClient;
import vanguard.claim.model.Claim;
import vanguard.claim.repository.ClaimRepository;
import vanguard.claim.service.ClaimService;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Vanguard Mutual - Comprehensive End-to-End Demonstration Test")
class ComprehensiveE2EDemonstrationTest {

	private ClaimRepository claimRepository;
	private PolicyClient policyClient;
	private SettlementClient settlementClient;
	private ClaimService claimService;

	private final String secret = "VanguardMutualInsuranceSuperSecretSigningKey2026!";

	@BeforeEach
	void setUp() {
		claimRepository = mock(ClaimRepository.class);
		policyClient = mock(PolicyClient.class);
		settlementClient = mock(SettlementClient.class);
		claimService = new ClaimService(claimRepository, policyClient, settlementClient);
	}

	private String generateToken(String username, String role) {
		var key = Keys.hmacShaKeyFor(secret.getBytes());
		return "Bearer " + Jwts.builder()
				.subject(username)
				.claim("username", username)
				.claim("role", role)
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + 3600000))
				.signWith(key)
				.compact();
	}

	@Test
	@Order(1)
	@DisplayName("E2E Step 1: RBAC Persona Setup & JWT Token Generation")
	void testStep1_RbacPersonaTokenGeneration() {
		String adminToken = generateToken("admin_vanguard", "ADMIN");
		String adjusterToken = generateToken("adjuster_sarah", "ADJUSTER");
		String holderToken = generateToken("holder_john", "POLICYHOLDER");

		assertThat(adminToken).startsWith("Bearer eyJ");
		assertThat(adjusterToken).startsWith("Bearer eyJ");
		assertThat(holderToken).startsWith("Bearer eyJ");
	}

	@Test
	@Order(2)
	@DisplayName("E2E Step 2: Policy Coverage Validation & Intake (Claim -> Policy)")
	void testStep2_ClaimValidationAgainstPolicy() {
		String holderToken = generateToken("holder_john", "POLICYHOLDER");

		// Active Policy $30,000 coverage
		when(policyClient.getPolicy(eq(101L), eq(holderToken))).thenReturn(Map.of(
				"policyId", 101L,
				"userId", 1L,
				"coverageAmount", "30000.00",
				"policyStatus", "ACTIVE"
		));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		// Submit valid claim $8,500
		Claim validClaim = new Claim();
		validClaim.setClaimId(1L);
		validClaim.setPolicyId(101L);
		validClaim.setClaimAmount(new BigDecimal("8500.00"));

		Map<String, Object> validResult = claimService.submitClaim(validClaim, holderToken);

		assertThat(validResult.get("status")).isEqualTo("success");
		assertThat(validClaim.getStatus()).isEqualTo("VALIDATED");

		// Submit excessive claim $45,000
		Claim excessiveClaim = new Claim();
		excessiveClaim.setClaimId(2L);
		excessiveClaim.setPolicyId(101L);
		excessiveClaim.setClaimAmount(new BigDecimal("45000.00"));

		Map<String, Object> excessResult = claimService.submitClaim(excessiveClaim, holderToken);

		assertThat(excessResult.get("status")).isEqualTo("error");
		assertThat(excessiveClaim.getStatus()).isEqualTo("REJECTED");
		assertThat(excessResult.get("message").toString()).contains("exceeds coverage limit");
	}

	@Test
	@Order(3)
	@DisplayName("E2E Step 3: Inactive Policy Claim Rejection")
	void testStep3_InactivePolicyClaimRejection() {
		String holderToken = generateToken("holder_john", "POLICYHOLDER");

		when(policyClient.getPolicy(eq(102L), eq(holderToken))).thenReturn(Map.of(
				"policyId", 102L,
				"userId", 2L,
				"coverageAmount", "20000.00",
				"policyStatus", "CANCELLED"
		));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Claim claim = new Claim();
		claim.setClaimId(3L);
		claim.setPolicyId(102L);
		claim.setClaimAmount(new BigDecimal("1500.00"));

		Map<String, Object> result = claimService.submitClaim(claim, holderToken);

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(claim.getStatus()).isEqualTo("REJECTED");
		assertThat(result.get("message").toString()).contains("Policy is not ACTIVE");
	}

	@Test
	@Order(4)
	@DisplayName("E2E Step 4: Claim Approval & Settlement Creation (Claim -> Settlement)")
	void testStep4_ClaimApprovalAndSettlementGeneration() {
		String adjusterToken = generateToken("adjuster_sarah", "ADJUSTER");

		Claim claim = new Claim();
		claim.setClaimId(10L);
		claim.setPolicyId(101L);
		claim.setClaimAmount(new BigDecimal("8500.00"));
		claim.setStatus("VALIDATED");

		when(claimRepository.findById(10L)).thenReturn(Optional.of(claim));
		when(settlementClient.createSettlement(eq(10L), eq(new BigDecimal("8500.00")), eq(adjusterToken)))
				.thenReturn(Map.of(
						"settlementId", 701L,
						"claimId", 10L,
						"approvedAmount", 8500.00,
						"paymentStatus", "PENDING"
				));
		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> approvalResult = claimService.approveClaim(10L, adjusterToken);

		assertThat(approvalResult.get("status")).isEqualTo("success");
		assertThat(claim.getStatus()).isEqualTo("APPROVED");

		@SuppressWarnings("unchecked")
		Map<String, Object> settlement = (Map<String, Object>) approvalResult.get("settlement");
		assertThat(settlement).isNotNull();
		assertThat(settlement.get("settlementId")).isEqualTo(701L);
		assertThat(settlement.get("paymentStatus")).isEqualTo("PENDING");
		assertThat(settlement.get("approvedAmount")).isEqualTo(8500.00);
	}
}
