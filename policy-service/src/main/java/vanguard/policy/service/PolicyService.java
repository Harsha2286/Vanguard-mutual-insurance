package vanguard.policy.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;

import vanguard.policy.model.Policy;
import vanguard.policy.repository.PolicyRepository;

@Service
public class PolicyService {

	private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "EXPIRED", "CANCELLED");

	private final PolicyRepository policyRepository;

	public PolicyService(PolicyRepository policyRepository) {
		this.policyRepository = policyRepository;
	}

	public Policy addPolicy(Policy policy) {
		if (policy == null) {
			throw new IllegalArgumentException("Policy payload cannot be null");
		}
		if (policy.getUserId() == null) {
			throw new IllegalArgumentException("User ID is required");
		}
		if (policy.getUserId() <= 0) {
			throw new IllegalArgumentException("User ID must be greater than zero");
		}
		if (policy.getCoverageAmount() == null || policy.getCoverageAmount().compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Coverage amount must be greater than zero");
		}
		if (policy.getPolicyStatus() == null || policy.getPolicyStatus().isBlank()) {
			policy.setPolicyStatus("ACTIVE");
		} else {
			String normalizedStatus = policy.getPolicyStatus().trim().toUpperCase();
			if (!ALLOWED_STATUSES.contains(normalizedStatus)) {
				throw new IllegalArgumentException("Invalid policy status. Allowed values: ACTIVE, EXPIRED, CANCELLED");
			}
			policy.setPolicyStatus(normalizedStatus);
		}
		return policyRepository.save(policy);
	}

	public List<Policy> getAllPolicies() {
		return policyRepository.findAll();
	}

	public Optional<Policy> getPolicyById(Long id) {
		return policyRepository.findById(id);
	}

	public Optional<Policy> updatePolicy(Long id, Policy updated) {
		return policyRepository.findById(id).map(existing -> {
			if (updated.getUserId() != null) {
				if (updated.getUserId() <= 0) {
					throw new IllegalArgumentException("User ID must be greater than zero");
				}
				existing.setUserId(updated.getUserId());
			}
			if (updated.getCoverageAmount() != null) {
				if (updated.getCoverageAmount().compareTo(BigDecimal.ZERO) <= 0) {
					throw new IllegalArgumentException("Coverage amount must be greater than zero");
				}
				existing.setCoverageAmount(updated.getCoverageAmount());
			}
			if (updated.getPolicyStatus() != null && !updated.getPolicyStatus().isBlank()) {
				String normalizedStatus = updated.getPolicyStatus().trim().toUpperCase();
				if (!ALLOWED_STATUSES.contains(normalizedStatus)) {
					throw new IllegalArgumentException("Invalid policy status. Allowed values: ACTIVE, EXPIRED, CANCELLED");
				}
				existing.setPolicyStatus(normalizedStatus);
			}
			return policyRepository.save(existing);
		});
	}

	public boolean deletePolicy(Long id) {
		if (!policyRepository.existsById(id)) {
			return false;
		}
		policyRepository.deleteById(id);
		return true;
	}
}
