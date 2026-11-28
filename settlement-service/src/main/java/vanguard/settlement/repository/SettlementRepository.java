package vanguard.settlement.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import vanguard.settlement.model.Settlement;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {

	boolean existsByClaimId(Long claimId);
}
