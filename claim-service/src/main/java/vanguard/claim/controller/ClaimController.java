package vanguard.claim.controller;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import vanguard.claim.model.Claim;
import vanguard.claim.service.ClaimService;

@RestController
@RequestMapping("/claims")
public class ClaimController {

	private final ClaimService claimService;

	public ClaimController(ClaimService claimService) {
		this.claimService = claimService;
	}

	@PostMapping
	public ResponseEntity<?> submitClaim(
			@RequestBody(required = false) Claim claim,
			@RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader) {
		if (claim == null) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Claim payload cannot be null"));
		}
		try {
			Map<String, Object> result = claimService.submitClaim(claim, authHeader);
			if ("error".equals(result.get("status"))) {
				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
			}
			return ResponseEntity.status(HttpStatus.CREATED).body(result);
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", e.getMessage()));
		}
	}

	@GetMapping
	public ResponseEntity<?> getAllClaims() {
		return ResponseEntity.ok(claimService.getAllClaims());
	}

	@GetMapping("/{id}")
	public ResponseEntity<?> getClaimById(@PathVariable Long id) {
		return claimService.getClaimById(id)
				.<ResponseEntity<?>>map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
						.body(Map.of("status", "error", "message", "Claim " + id + " not found")));
	}

	@RequestMapping(value = "/{id}/approve", method = {RequestMethod.POST, RequestMethod.PUT})
	public ResponseEntity<?> approveClaim(
			@PathVariable Long id,
			@RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader) {
		Map<String, Object> result = claimService.approveClaim(id, authHeader);
		if ("error".equals(result.get("status"))) {
			String message = String.valueOf(result.get("message"));
			if (message.contains("not found")) {
				return ResponseEntity.status(HttpStatus.NOT_FOUND).body(result);
			}
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(result);
		}
		return ResponseEntity.ok(result);
	}

	@RequestMapping(value = "/{id}/reject", method = {RequestMethod.POST, RequestMethod.PUT})
	public ResponseEntity<?> rejectClaim(@PathVariable Long id) {
		Map<String, Object> result = claimService.rejectClaim(id);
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
