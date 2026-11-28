package vanguard.policy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import vanguard.policy.model.Policy;
import vanguard.policy.repository.PolicyRepository;

@DisplayName("Policy Service - Comprehensive Unit & Validation Tests (AssertJ)")
class PolicyValidationUnitTest {

	private PolicyRepository policyRepository;
	private PolicyService policyService;

	@BeforeEach
	void setUp() {
		policyRepository = mock(PolicyRepository.class);
		policyService = new PolicyService(policyRepository);
	}

	@Test
	@DisplayName("Validation: Null policy payload throws IllegalArgumentException")
	void testAddPolicy_NullPolicy() {
		assertThatThrownBy(() -> policyService.addPolicy(null))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Policy payload cannot be null");
	}

	@Test
	@DisplayName("Validation: Null user ID throws IllegalArgumentException")
	void testAddPolicy_NullUserId() {
		Policy policy = new Policy();
		policy.setCoverageAmount(new BigDecimal("10000.00"));

		assertThatThrownBy(() -> policyService.addPolicy(policy))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("User ID is required");
	}

	@Test
	@DisplayName("Validation: Coverage amount must be strictly greater than zero")
	void testAddPolicy_InvalidCoverageAmount() {
		Policy policyNull = new Policy();
		policyNull.setUserId(1L);
		assertThatThrownBy(() -> policyService.addPolicy(policyNull))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Coverage amount must be greater than zero");

		Policy policyZero = new Policy();
		policyZero.setUserId(1L);
		policyZero.setCoverageAmount(BigDecimal.ZERO);
		assertThatThrownBy(() -> policyService.addPolicy(policyZero))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Coverage amount must be greater than zero");

		Policy policyNegative = new Policy();
		policyNegative.setUserId(1L);
		policyNegative.setCoverageAmount(new BigDecimal("-1000.00"));
		assertThatThrownBy(() -> policyService.addPolicy(policyNegative))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Coverage amount must be greater than zero");
	}

	@Test
	@DisplayName("Defaulting: Missing or blank policy status defaults to ACTIVE")
	void testAddPolicy_DefaultStatusActive() {
		Policy policy = new Policy();
		policy.setUserId(10L);
		policy.setCoverageAmount(new BigDecimal("15000.00"));
		policy.setPolicyStatus(null);

		when(policyRepository.save(any(Policy.class))).thenAnswer(inv -> inv.getArgument(0));

		Policy saved = policyService.addPolicy(policy);
		assertThat(saved.getPolicyStatus()).isEqualTo("ACTIVE");
		assertThat(saved.getCoverageAmount()).isEqualByComparingTo("15000.00");
	}

	@Test
	@DisplayName("Normalization: Status input is trimmed and converted to uppercase")
	void testAddPolicy_StatusNormalization() {
		Policy policy = new Policy();
		policy.setUserId(10L);
		policy.setCoverageAmount(new BigDecimal("15000.00"));
		policy.setPolicyStatus("  active  ");

		when(policyRepository.save(any(Policy.class))).thenAnswer(inv -> inv.getArgument(0));

		Policy saved = policyService.addPolicy(policy);
		assertThat(saved.getPolicyStatus()).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Update: Non-existent policy update returns Optional.empty()")
	void testUpdatePolicy_NotFound() {
		when(policyRepository.findById(99L)).thenReturn(Optional.empty());

		Optional<Policy> result = policyService.updatePolicy(99L, new Policy());
		assertThat(result).isEmpty();
	}

	@Test
	@DisplayName("Delete: Non-existent policy deletion returns false")
	void testDeletePolicy_NotFound() {
		when(policyRepository.existsById(99L)).thenReturn(false);

		boolean deleted = policyService.deletePolicy(99L);
		assertThat(deleted).isFalse();
	}

	@Test
	@DisplayName("Delete: Existing policy deletion deletes and returns true")
	void testDeletePolicy_Success() {
		when(policyRepository.existsById(1L)).thenReturn(true);

		boolean deleted = policyService.deletePolicy(1L);
		assertThat(deleted).isTrue();
		verify(policyRepository).deleteById(1L);
	}
}
