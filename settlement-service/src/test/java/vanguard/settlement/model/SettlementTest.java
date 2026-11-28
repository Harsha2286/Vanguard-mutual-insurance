package vanguard.settlement.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class SettlementTest {

	@Test
	void testGettersAndSetters() {
		Settlement s = new Settlement();
		s.setSettlementId(20L);
		s.setClaimId(15L);
		s.setApprovedAmount(new BigDecimal("7500.00"));
		s.setPaymentStatus("PAID");

		assertEquals(20L, s.getSettlementId());
		assertEquals(15L, s.getClaimId());
		assertEquals(new BigDecimal("7500.00"), s.getApprovedAmount());
		assertEquals("PAID", s.getPaymentStatus());
	}
}
