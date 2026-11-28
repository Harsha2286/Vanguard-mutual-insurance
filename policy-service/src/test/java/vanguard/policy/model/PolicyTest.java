package vanguard.policy.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PolicyTest {

	@Test
	void testGettersAndSetters() {
		Policy policy = new Policy();
		policy.setPolicyId(5L);
		policy.setUserId(2L);
		policy.setCoverageAmount(new BigDecimal("25000.00"));
		policy.setPolicyStatus("ACTIVE");

		assertEquals(5L, policy.getPolicyId());
		assertEquals(2L, policy.getUserId());
		assertEquals(new BigDecimal("25000.00"), policy.getCoverageAmount());
		assertEquals("ACTIVE", policy.getPolicyStatus());
	}
}
