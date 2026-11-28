package vanguard.settlement.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import vanguard.settlement.model.Settlement;
import vanguard.settlement.repository.SettlementRepository;

@Service
public class SettlementService {

	private final SettlementRepository settlementRepository;

	public SettlementService(SettlementRepository settlementRepository) {
		this.settlementRepository = settlementRepository;
	}

	/** Created by Claim Service once an adjuster approves a validated claim. */
	public Settlement createSettlement(Settlement settlement) {
		if (settlement == null) {
			throw new IllegalArgumentException("Settlement payload cannot be null");
		}
		if (settlement.getClaimId() == null) {
			throw new IllegalArgumentException("Claim ID is required");
		}
		if (settlement.getApprovedAmount() == null || settlement.getApprovedAmount().compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Approved amount must be greater than zero");
		}
		if (settlement.getPaymentStatus() == null || settlement.getPaymentStatus().isBlank()) {
			settlement.setPaymentStatus("PENDING");
		} else {
			settlement.setPaymentStatus(settlement.getPaymentStatus().trim().toUpperCase());
		}
		return settlementRepository.save(settlement);
	}

	public List<Settlement> getAllSettlements() {
		return settlementRepository.findAll();
	}

	public Optional<Settlement> getSettlementById(Long id) {
		return settlementRepository.findById(id);
	}

	/** Executes the payout, marking the settlement PAID (or FAILED). */
	public Map<String, Object> pay(Long id) {
		var settlementOpt = settlementRepository.findById(id);
		if (settlementOpt.isEmpty()) {
			return notFound(id);
		}
		Settlement settlement = settlementOpt.get();
		if (!"PENDING".equalsIgnoreCase(settlement.getPaymentStatus())) {
			return errorResponse(settlement, "Settlement is not PENDING (current status: " + settlement.getPaymentStatus() + ")");
		}
		settlement.setPaymentStatus("PAID");
		settlementRepository.save(settlement);

		Map<String, Object> response = new HashMap<>();
		response.put("status", "success");
		response.put("message", "Payout of " + settlement.getApprovedAmount() + " executed for claim " + settlement.getClaimId());
		response.put("settlement", settlement);
		return response;
	}

	private Map<String, Object> notFound(Long id) {
		Map<String, Object> response = new HashMap<>();
		response.put("status", "error");
		response.put("message", "Settlement " + id + " not found");
		return response;
	}

	private Map<String, Object> errorResponse(Settlement settlement, String message) {
		Map<String, Object> response = new HashMap<>();
		response.put("status", "error");
		response.put("message", message);
		response.put("settlement", settlement);
		return response;
	}
}
