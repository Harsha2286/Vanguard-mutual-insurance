package vanguard.policy.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import vanguard.policy.model.Policy;
import vanguard.policy.repository.PolicyRepository;

class PolicyServiceTest {

	private PolicyRepository policyRepository;
	private PolicyService policyService;

	@BeforeEach
	void setUp() {
		policyRepository = mock(PolicyRepository.class);
		policyService = new PolicyService(policyRepository);
	}

	@Test
	void testAddPolicy_Success_DefaultStatusActive() {
		Policy policy = new Policy();
		policy.setUserId(1L);
		policy.setCoverageAmount(new BigDecimal("10000.00"));

		when(policyRepository.save(any(Policy.class))).thenAnswer(inv -> inv.getArgument(0));

		Policy saved = policyService.addPolicy(policy);
		assertEquals("ACTIVE", saved.getPolicyStatus());
		assertEquals(new BigDecimal("10000.00"), saved.getCoverageAmount());
		assertEquals(1L, saved.getUserId());
	}

	@Test
	void testAddPolicy_CustomStatus() {
		Policy policy = new Policy();
		policy.setUserId(2L);
		policy.setCoverageAmount(new BigDecimal("5000.00"));
		policy.setPolicyStatus("EXPIRED");

		when(policyRepository.save(any(Policy.class))).thenAnswer(inv -> inv.getArgument(0));

		Policy saved = policyService.addPolicy(policy);
		assertEquals("EXPIRED", saved.getPolicyStatus());
	}

	@Test
	void testAddPolicy_MissingUserId_ThrowsException() {
		Policy policy = new Policy();
		policy.setCoverageAmount(new BigDecimal("5000.00"));

		assertThrows(IllegalArgumentException.class, () -> policyService.addPolicy(policy));
	}

	@Test
	void testAddPolicy_InvalidCoverageAmount_ThrowsException() {
		Policy policy = new Policy();
		policy.setUserId(1L);
		policy.setCoverageAmount(new BigDecimal("-100.00"));

		assertThrows(IllegalArgumentException.class, () -> policyService.addPolicy(policy));
	}

	@Test
	void testGetAllPolicies() {
		Policy p1 = new Policy();
		p1.setPolicyId(1L);
		Policy p2 = new Policy();
		p2.setPolicyId(2L);

		when(policyRepository.findAll()).thenReturn(List.of(p1, p2));

		List<Policy> all = policyService.getAllPolicies();
		assertEquals(2, all.size());
	}

	@Test
	void testGetPolicyById_Found() {
		Policy policy = new Policy();
		policy.setPolicyId(1L);
		when(policyRepository.findById(1L)).thenReturn(Optional.of(policy));

		Optional<Policy> result = policyService.getPolicyById(1L);
		assertTrue(result.isPresent());
		assertEquals(1L, result.get().getPolicyId());
	}

	@Test
	void testGetPolicyById_NotFound() {
		when(policyRepository.findById(99L)).thenReturn(Optional.empty());

		Optional<Policy> result = policyService.getPolicyById(99L);
		assertTrue(result.isEmpty());
	}

	@Test
	void testUpdatePolicy_Success() {
		Policy existing = new Policy();
		existing.setPolicyId(1L);
		existing.setUserId(1L);
		existing.setCoverageAmount(new BigDecimal("5000.00"));
		existing.setPolicyStatus("ACTIVE");

		Policy updateData = new Policy();
		updateData.setCoverageAmount(new BigDecimal("15000.00"));
		updateData.setPolicyStatus("CANCELLED");

		when(policyRepository.findById(1L)).thenReturn(Optional.of(existing));
		when(policyRepository.save(existing)).thenReturn(existing);

		Optional<Policy> updated = policyService.updatePolicy(1L, updateData);
		assertTrue(updated.isPresent());
		assertEquals(new BigDecimal("15000.00"), updated.get().getCoverageAmount());
		assertEquals("CANCELLED", updated.get().getPolicyStatus());
	}

	@Test
	void testUpdatePolicy_InvalidCoverageAmount_ThrowsException() {
		Policy existing = new Policy();
		existing.setPolicyId(1L);
		when(policyRepository.findById(1L)).thenReturn(Optional.of(existing));

		Policy updateData = new Policy();
		updateData.setCoverageAmount(BigDecimal.ZERO);

		assertThrows(IllegalArgumentException.class, () -> policyService.updatePolicy(1L, updateData));
	}

	@Test
	void testUpdatePolicy_NotFound() {
		when(policyRepository.findById(99L)).thenReturn(Optional.empty());

		Policy updateData = new Policy();
		updateData.setCoverageAmount(new BigDecimal("20000.00"));

		Optional<Policy> result = policyService.updatePolicy(99L, updateData);
		assertTrue(result.isEmpty());
	}

	@Test
	void testDeletePolicy_Success() {
		when(policyRepository.existsById(1L)).thenReturn(true);

		boolean deleted = policyService.deletePolicy(1L);
		assertTrue(deleted);
		verify(policyRepository).deleteById(1L);
	}

	@Test
	void testDeletePolicy_NotFound() {
		when(policyRepository.existsById(99L)).thenReturn(false);

		boolean deleted = policyService.deletePolicy(99L);
		assertFalse(deleted);
	}

	@Test
	void testAddPolicy_InvalidStatus_ThrowsException() {
		Policy policy = new Policy();
		policy.setUserId(1L);
		policy.setCoverageAmount(new BigDecimal("5000.00"));
		policy.setPolicyStatus("UNKNOWN_STATUS");

		assertThrows(IllegalArgumentException.class, () -> policyService.addPolicy(policy));
	}

	@Test
	void testUpdatePolicy_InvalidStatus_ThrowsException() {
		Policy existing = new Policy();
		existing.setPolicyId(1L);
		when(policyRepository.findById(1L)).thenReturn(Optional.of(existing));

		Policy updateData = new Policy();
		updateData.setPolicyStatus("BOGUS");

		assertThrows(IllegalArgumentException.class, () -> policyService.updatePolicy(1L, updateData));
	}
}
