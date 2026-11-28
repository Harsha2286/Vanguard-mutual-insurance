package vanguard.settlement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import vanguard.settlement.model.Settlement;
import vanguard.settlement.repository.SettlementRepository;

class SettlementServiceTest {

	private SettlementRepository settlementRepository;
	private SettlementService settlementService;

	@BeforeEach
	void setUp() {
		settlementRepository = mock(SettlementRepository.class);
		settlementService = new SettlementService(settlementRepository);
	}

	@Test
	void testCreateSettlement_Success_DefaultPending() {
		Settlement s = new Settlement();
		s.setClaimId(1L);
		s.setApprovedAmount(new BigDecimal("5000.00"));

		when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> inv.getArgument(0));

		Settlement created = settlementService.createSettlement(s);
		assertEquals("PENDING", created.getPaymentStatus());
		assertEquals(new BigDecimal("5000.00"), created.getApprovedAmount());
		assertEquals(1L, created.getClaimId());
		verify(settlementRepository).save(created);
	}

	@Test
	void testCreateSettlement_PreservesCustomStatus() {
		Settlement s = new Settlement();
		s.setClaimId(2L);
		s.setApprovedAmount(new BigDecimal("3000.00"));
		s.setPaymentStatus("PAID");

		when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> inv.getArgument(0));

		Settlement created = settlementService.createSettlement(s);
		assertEquals("PAID", created.getPaymentStatus());
	}

	@Test
	void testCreateSettlement_MissingClaimId_Throws() {
		Settlement s = new Settlement();
		s.setApprovedAmount(new BigDecimal("1000.00"));

		assertThrows(IllegalArgumentException.class, () -> settlementService.createSettlement(s));
	}

	@Test
	void testCreateSettlement_NegativeAmount_Throws() {
		Settlement s = new Settlement();
		s.setClaimId(1L);
		s.setApprovedAmount(new BigDecimal("-100.00"));

		assertThrows(IllegalArgumentException.class, () -> settlementService.createSettlement(s));
	}

	@Test
	void testCreateSettlement_NullPayload_Throws() {
		assertThrows(IllegalArgumentException.class, () -> settlementService.createSettlement(null));
	}

	@Test
	void testGetAllSettlements() {
		Settlement s1 = new Settlement();
		s1.setSettlementId(1L);
		when(settlementRepository.findAll()).thenReturn(List.of(s1));

		List<Settlement> list = settlementService.getAllSettlements();
		assertEquals(1, list.size());
	}

	@Test
	void testGetSettlementById_Found() {
		Settlement s = new Settlement();
		s.setSettlementId(10L);
		when(settlementRepository.findById(10L)).thenReturn(Optional.of(s));

		Optional<Settlement> result = settlementService.getSettlementById(10L);
		assertTrue(result.isPresent());
		assertEquals(10L, result.get().getSettlementId());
	}

	@Test
	void testGetSettlementById_NotFound() {
		when(settlementRepository.findById(99L)).thenReturn(Optional.empty());

		Optional<Settlement> result = settlementService.getSettlementById(99L);
		assertTrue(result.isEmpty());
	}

	@Test
	void testPay_Success() {
		Settlement s = new Settlement();
		s.setSettlementId(1L);
		s.setClaimId(5L);
		s.setApprovedAmount(new BigDecimal("4500.00"));
		s.setPaymentStatus("PENDING");

		when(settlementRepository.findById(1L)).thenReturn(Optional.of(s));
		when(settlementRepository.save(s)).thenReturn(s);

		Map<String, Object> result = settlementService.pay(1L);
		assertEquals("success", result.get("status"));
		assertEquals("PAID", s.getPaymentStatus());
		assertTrue(result.get("message").toString().contains("Payout of 4500.00 executed"));
		verify(settlementRepository).save(s);
	}

	@Test
	void testPay_AlreadyPaid_ReturnsError() {
		Settlement s = new Settlement();
		s.setSettlementId(1L);
		s.setPaymentStatus("PAID");

		when(settlementRepository.findById(1L)).thenReturn(Optional.of(s));

		Map<String, Object> result = settlementService.pay(1L);
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("Settlement is not PENDING"));
	}

	@Test
	void testPay_NotFound_ReturnsError() {
		when(settlementRepository.findById(99L)).thenReturn(Optional.empty());

		Map<String, Object> result = settlementService.pay(99L);
		assertEquals("error", result.get("status"));
		assertTrue(result.get("message").toString().contains("not found"));
	}

	@Test
	void testCreateSettlement_DuplicateClaimId_Throws() {
		Settlement s = new Settlement();
		s.setClaimId(1L);
		s.setApprovedAmount(new BigDecimal("2500.00"));

		when(settlementRepository.existsByClaimId(1L)).thenReturn(true);

		assertThrows(IllegalArgumentException.class, () -> settlementService.createSettlement(s));
	}

	@Test
	void testCreateSettlement_InvalidPaymentStatus_Throws() {
		Settlement s = new Settlement();
		s.setClaimId(3L);
		s.setApprovedAmount(new BigDecimal("2500.00"));
		s.setPaymentStatus("UNKNOWN");

		when(settlementRepository.existsByClaimId(3L)).thenReturn(false);

		assertThrows(IllegalArgumentException.class, () -> settlementService.createSettlement(s));
	}
}
