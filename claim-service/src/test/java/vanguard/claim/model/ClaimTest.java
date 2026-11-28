package vanguard.claim.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ClaimTest {

	@Test
	void testGettersAndSetters() {
		Claim claim = new Claim();
		claim.setClaimId(10L);
		claim.setPolicyId(5L);
		claim.setClaimAmount(new BigDecimal("3500.50"));
		claim.setStatus("VALIDATED");

		assertEquals(10L, claim.getClaimId());
		assertEquals(5L, claim.getPolicyId());
		assertEquals(new BigDecimal("3500.50"), claim.getClaimAmount());
		assertEquals("VALIDATED", claim.getStatus());
	}
}
