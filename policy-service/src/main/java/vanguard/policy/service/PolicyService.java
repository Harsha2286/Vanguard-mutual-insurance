package vanguard.policy.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import vanguard.policy.model.Policy;
import vanguard.policy.repository.PolicyRepository;

@Service
public class PolicyService {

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
		if (policy.getCoverageAmount() == null || policy.getCoverageAmount().compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Coverage amount must be greater than zero");
		}
		if (policy.getPolicyStatus() == null || policy.getPolicyStatus().isBlank()) {
			policy.setPolicyStatus("ACTIVE");
		} else {
			policy.setPolicyStatus(policy.getPolicyStatus().trim().toUpperCase());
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
				existing.setUserId(updated.getUserId());
			}
			if (updated.getCoverageAmount() != null) {
				if (updated.getCoverageAmount().compareTo(BigDecimal.ZERO) <= 0) {
					throw new IllegalArgumentException("Coverage amount must be greater than zero");
				}
				existing.setCoverageAmount(updated.getCoverageAmount());
			}
			if (updated.getPolicyStatus() != null && !updated.getPolicyStatus().isBlank()) {
				existing.setPolicyStatus(updated.getPolicyStatus().trim().toUpperCase());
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
