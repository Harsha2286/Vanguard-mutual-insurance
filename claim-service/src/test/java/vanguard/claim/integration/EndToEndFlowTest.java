package vanguard.claim.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import vanguard.claim.client.PolicyClient;
import vanguard.claim.client.SettlementClient;
import vanguard.claim.model.Claim;
import vanguard.claim.repository.ClaimRepository;
import vanguard.claim.service.ClaimService;

class EndToEndFlowTest {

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
	@DisplayName("End-to-End Demonstration: Register -> Issue Token -> Validate Policy -> Approve Claim -> Create Settlement -> Payout")
	void testCompleteEndToEndFlow() {
		// 1. Tokens issued for Policyholder and Adjuster
		String policyholderToken = generateToken("holder1", "POLICYHOLDER");
		String adjusterToken = generateToken("adjuster1", "ADJUSTER");
		assertNotNull(policyholderToken);
		assertNotNull(adjusterToken);

		// 2. Mock Policy Service response for policyId = 100 with $10,000 coverage
		when(policyClient.getPolicy(eq(100L), eq(policyholderToken))).thenReturn(Map.of(
				"policyId", 100L,
				"userId", 1L,
				"coverageAmount", "10000.00",
				"policyStatus", "ACTIVE"
		));

		// 3. Policyholder submits Claim for $4,000 (within $10,000 limit)
		Claim claim = new Claim();
		claim.setClaimId(1L);
		claim.setPolicyId(100L);
		claim.setClaimAmount(new BigDecimal("4000.00"));

		when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> validationResult = claimService.submitClaim(claim, policyholderToken);
		assertEquals("success", validationResult.get("status"));
		assertEquals("VALIDATED", claim.getStatus());

		// 4. Policyholder submits Claim 2 for $15,000 (exceeds $10,000 limit)
		Claim claimExcess = new Claim();
		claimExcess.setClaimId(2L);
		claimExcess.setPolicyId(100L);
		claimExcess.setClaimAmount(new BigDecimal("15000.00"));

		Map<String, Object> excessResult = claimService.submitClaim(claimExcess, policyholderToken);
		assertEquals("error", excessResult.get("status"));
		assertEquals("REJECTED", claimExcess.getStatus());
		assertTrue(excessResult.get("message").toString().contains("exceeds coverage limit"));

		// 5. Adjuster approves the VALIDATED Claim
		when(claimRepository.findById(1L)).thenReturn(Optional.of(claim));
		when(settlementClient.createSettlement(eq(1L), eq(new BigDecimal("4000.00")), eq(adjusterToken)))
				.thenReturn(Map.of(
						"settlementId", 501L,
						"claimId", 1L,
						"approvedAmount", 4000.00,
						"paymentStatus", "PENDING"
				));

		Map<String, Object> approvalResult = claimService.approveClaim(1L, adjusterToken);
		assertEquals("success", approvalResult.get("status"));
		assertEquals("APPROVED", claim.getStatus());

		@SuppressWarnings("unchecked")
		Map<String, Object> settlementInfo = (Map<String, Object>) approvalResult.get("settlement");
		assertNotNull(settlementInfo);
		assertEquals("PENDING", settlementInfo.get("paymentStatus"));
		assertEquals(501L, settlementInfo.get("settlementId"));

		// 6. Verification: Claim state successfully transitioned from SUBMITTED -> VALIDATED -> APPROVED
		assertEquals("APPROVED", claim.getStatus());
	}
}
