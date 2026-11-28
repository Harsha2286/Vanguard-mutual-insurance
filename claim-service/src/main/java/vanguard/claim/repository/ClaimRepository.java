package vanguard.claim.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import vanguard.claim.model.Claim;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

	List<Claim> findByPolicyId(Long policyId);
}
