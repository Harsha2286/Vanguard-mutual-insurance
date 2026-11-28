package vanguard.claim.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import vanguard.claim.client.PolicyClient;
import vanguard.claim.client.SettlementClient;
import vanguard.claim.model.Claim;
import vanguard.claim.repository.ClaimRepository;

@Service
public class ClaimService {

	private final ClaimRepository claimRepository;
	private final PolicyClient policyClient;
	private final SettlementClient settlementClient;

	public ClaimService(ClaimRepository claimRepository, PolicyClient policyClient, SettlementClient settlementClient) {
		this.claimRepository = claimRepository;
		this.policyClient = policyClient;
		this.settlementClient = settlementClient;
	}

	/**
	 * Submits a claim and immediately runs it through Policy Service
	 * (Claim -> Policy) to check the policy is ACTIVE and the claim amount
	 * is within the coverage limit.
	 */
	public Map<String, Object> submitClaim(Claim claim, String bearerToken) {
		if (claim == null) {
			throw new IllegalArgumentException("Claim payload cannot be null");
		}
		if (claim.getPolicyId() == null) {
			throw new IllegalArgumentException("Policy ID is required");
		}
		if (claim.getClaimAmount() == null || claim.getClaimAmount().compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Claim amount must be greater than zero");
		}

		Map<String, Object> policy = policyClient.getPolicy(claim.getPolicyId(), bearerToken);

		if (policy == null || "error".equals(policy.get("status")) || policy.get("coverageAmount") == null) {
			claim.setStatus("REJECTED");
			claimRepository.save(claim);
			String errMsg = (policy != null && policy.containsKey("message"))
					? String.valueOf(policy.get("message"))
					: "Policy not found or unreachable";
			return response(claim, "error", "Policy lookup failed: " + errMsg);
		}

		String policyStatus = String.valueOf(policy.get("policyStatus"));
		BigDecimal coverageAmount = new BigDecimal(String.valueOf(policy.get("coverageAmount")));

		BigDecimal usedCoverage = calculateUsedCoverage(claim.getPolicyId(), claim.getClaimId());
		BigDecimal remainingCoverage = coverageAmount.subtract(usedCoverage).max(BigDecimal.ZERO);

		boolean withinCoverage = claim.getClaimAmount().compareTo(remainingCoverage) <= 0;
		boolean policyActive = "ACTIVE".equalsIgnoreCase(policyStatus);

		if (policyActive && withinCoverage) {
			claim.setStatus("VALIDATED");
			claimRepository.save(claim);
			return response(claim, "success", "Claim validated against policy " + claim.getPolicyId());
		} else {
			claim.setStatus("REJECTED");
			claimRepository.save(claim);
			String reason;
			if (!policyActive) {
				reason = "Policy is not ACTIVE (status: " + policyStatus + ")";
			} else if (usedCoverage.compareTo(BigDecimal.ZERO) > 0) {
				reason = "Claim amount exceeds coverage limit (remaining coverage: " + remainingCoverage + " of " + coverageAmount + ")";
			} else {
				reason = "Claim amount exceeds coverage limit";
			}
			return response(claim, "error", reason);
		}
	}

	private BigDecimal calculateUsedCoverage(Long policyId, Long excludeClaimId) {
		List<Claim> existingClaims = claimRepository.findByPolicyId(policyId);
		if (existingClaims == null || existingClaims.isEmpty()) {
			return BigDecimal.ZERO;
		}
		BigDecimal total = BigDecimal.ZERO;
		for (Claim existing : existingClaims) {
			if (existing == null || existing.getClaimAmount() == null) {
				continue;
			}
			if (excludeClaimId != null && excludeClaimId.equals(existing.getClaimId())) {
				continue;
			}
			if ("VALIDATED".equalsIgnoreCase(existing.getStatus()) || "APPROVED".equalsIgnoreCase(existing.getStatus())) {
				total = total.add(existing.getClaimAmount());
			}
		}
		return total;
	}

	public List<Claim> getAllClaims() {
		return claimRepository.findAll();
	}

	public Optional<Claim> getClaimById(Long id) {
		return claimRepository.findById(id);
	}

	/**
	 * Approves a previously VALIDATED claim and triggers claim -> settlement
	 * creation (Claim -> Settlement) for payout processing.
	 */
	public Map<String, Object> approveClaim(Long id, String bearerToken) {
		var claimOpt = claimRepository.findById(id);
		if (claimOpt.isEmpty()) {
			return notFound(id);
		}

		Claim claim = claimOpt.get();
		if (!"VALIDATED".equals(claim.getStatus())) {
			return response(claim, "error", "Only VALIDATED claims can be approved (current status: " + claim.getStatus() + ")");
		}

		if (claim.getPolicyId() != null) {
			Map<String, Object> policy = policyClient.getPolicy(claim.getPolicyId(), bearerToken);
			if (policy != null && !policy.isEmpty()) {
				if ("error".equals(policy.get("status"))) {
					String errMsg = policy.containsKey("message")
							? String.valueOf(policy.get("message"))
							: "Policy not found or unreachable";
					return response(claim, "error", "Policy verification failed before approval: " + errMsg);
				}
				Object statusObj = policy.get("policyStatus");
				if (statusObj != null && !"ACTIVE".equalsIgnoreCase(String.valueOf(statusObj))) {
					return response(claim, "error", "Cannot approve claim: Policy is no longer ACTIVE (status: " + statusObj + ")");
				}
			}
		}

		Map<String, Object> settlement = settlementClient.createSettlement(claim.getClaimId(), claim.getClaimAmount(), bearerToken);
		if (settlement == null || "error".equals(settlement.get("status"))) {
			String errMsg = (settlement != null && settlement.containsKey("message"))
					? String.valueOf(settlement.get("message"))
					: "Settlement service unavailable";
			return response(claim, "error", "Settlement creation failed: " + errMsg);
		}

		claim.setStatus("APPROVED");
		claimRepository.save(claim);

		Map<String, Object> result = new HashMap<>();
		result.put("status", "success");
		result.put("message", "Claim approved and settlement created");
		result.put("claim", claim);
		result.put("settlement", settlement);
		return result;
	}

	public Map<String, Object> rejectClaim(Long id) {
		var claimOpt = claimRepository.findById(id);
		if (claimOpt.isEmpty()) {
			return notFound(id);
		}
		Claim claim = claimOpt.get();
		if ("APPROVED".equalsIgnoreCase(claim.getStatus()) || "REJECTED".equalsIgnoreCase(claim.getStatus())) {
			return response(claim, "error", "Cannot reject claim with status " + claim.getStatus());
		}
		claim.setStatus("REJECTED");
		claimRepository.save(claim);
		return response(claim, "success", "Claim rejected");
	}

	private Map<String, Object> response(Claim claim, String status, String message) {
		Map<String, Object> response = new HashMap<>();
		response.put("status", status);
		response.put("message", message);
		response.put("claim", claim);
		return response;
	}

	private Map<String, Object> notFound(Long id) {
		Map<String, Object> response = new HashMap<>();
		response.put("status", "error");
		response.put("message", "Claim " + id + " not found");
		return response;
	}
}
