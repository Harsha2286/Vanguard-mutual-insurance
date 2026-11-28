package vanguard.settlement.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import vanguard.settlement.model.Settlement;
import vanguard.settlement.service.SettlementService;

@RestController
@RequestMapping("/settlements")
public class SettlementController {

	private final SettlementService settlementService;

	public SettlementController(SettlementService settlementService) {
		this.settlementService = settlementService;
	}

	// Called by Claim Service (Claim -> Settlement) after claim approval.
	@PostMapping
	public ResponseEntity<?> createSettlement(@RequestBody(required = false) Settlement settlement) {
		if (settlement == null) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Settlement payload cannot be null"));
		}
		try {
			Settlement created = settlementService.createSettlement(settlement);
			return ResponseEntity.status(HttpStatus.CREATED).body(created);
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", e.getMessage()));
		}
	}

	@GetMapping
	public ResponseEntity<?> getAllSettlements() {
		return ResponseEntity.ok(settlementService.getAllSettlements());
	}

	@GetMapping("/{id}")
	public ResponseEntity<?> getSettlementById(@PathVariable Long id) {
		return settlementService.getSettlementById(id)
				.<ResponseEntity<?>>map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
						.body(Map.of("status", "error", "message", "Settlement " + id + " not found")));
	}

	@RequestMapping(value = "/{id}/pay", method = {RequestMethod.POST, RequestMethod.PUT})
	public ResponseEntity<?> pay(@PathVariable Long id) {
		Map<String, Object> result = settlementService.pay(id);
		if ("error".equals(result.get("status"))) {
			String message = String.valueOf(result.get("message"));
			if (message.contains("not found")) {
				return ResponseEntity.status(HttpStatus.NOT_FOUND).body(result);
			}
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
		}
		return ResponseEntity.ok(result);
	}
}
