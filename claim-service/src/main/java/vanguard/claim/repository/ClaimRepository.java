package vanguard.claim.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import vanguard.claim.model.Claim;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
}
