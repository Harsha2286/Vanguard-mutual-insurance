package vanguard.policy.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vanguard.policy.model.Policy;
import vanguard.policy.service.PolicyService;

@RestController
@RequestMapping("/policies")
public class PolicyController {

	private final PolicyService policyService;

	public PolicyController(PolicyService policyService) {
		this.policyService = policyService;
	}

	@PostMapping
	public ResponseEntity<?> createPolicy(@RequestBody(required = false) Policy policy) {
		if (policy == null) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Request body is required"));
		}
		try {
			Policy saved = policyService.addPolicy(policy);
			return ResponseEntity.status(HttpStatus.CREATED).body(saved);
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", e.getMessage()));
		}
	}

	@GetMapping
	public ResponseEntity<?> getAllPolicies() {
		return ResponseEntity.ok(policyService.getAllPolicies());
	}

	// Called directly by adjusters/policyholders AND by Claim Service
	// (Claim -> Policy) to check coverage before validating a claim.
	@GetMapping("/{id}")
	public ResponseEntity<?> getPolicyById(@PathVariable Long id) {
		return policyService.getPolicyById(id)
				.<ResponseEntity<?>>map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
						.body(Map.of("status", "error", "message", "Policy " + id + " not found")));
	}

	@PutMapping("/{id}")
	public ResponseEntity<?> updatePolicy(@PathVariable Long id, @RequestBody(required = false) Policy policy) {
		if (policy == null) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Request body is required"));
		}
		try {
			return policyService.updatePolicy(id, policy)
					.<ResponseEntity<?>>map(ResponseEntity::ok)
					.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
							.body(Map.of("status", "error", "message", "Policy " + id + " not found")));
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body(Map.of("status", "error", "message", e.getMessage()));
		}
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<?> deletePolicy(@PathVariable Long id) {
		boolean deleted = policyService.deletePolicy(id);
		if (!deleted) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND)
					.body(Map.of("status", "error", "message", "Policy " + id + " not found"));
		}
		return ResponseEntity.ok(Map.of("status", "success", "message", "Policy " + id + " deleted"));
	}
}
