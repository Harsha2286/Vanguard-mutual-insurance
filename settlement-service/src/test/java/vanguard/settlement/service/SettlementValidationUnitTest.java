package vanguard.settlement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import vanguard.settlement.model.Settlement;
import vanguard.settlement.repository.SettlementRepository;

@DisplayName("Settlement Service - Comprehensive Unit & Validation Tests (AssertJ)")
class SettlementValidationUnitTest {

	private SettlementRepository settlementRepository;
	private SettlementService settlementService;

	@BeforeEach
	void setUp() {
		settlementRepository = mock(SettlementRepository.class);
		settlementService = new SettlementService(settlementRepository);
	}

	@Test
	@DisplayName("Validation: Null settlement payload throws IllegalArgumentException")
	void testCreateSettlement_NullPayload() {
		assertThatThrownBy(() -> settlementService.createSettlement(null))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Settlement payload cannot be null");
	}

	@Test
	@DisplayName("Validation: Null claim ID throws IllegalArgumentException")
	void testCreateSettlement_NullClaimId() {
		Settlement s = new Settlement();
		s.setApprovedAmount(new BigDecimal("500.00"));

		assertThatThrownBy(() -> settlementService.createSettlement(s))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Claim ID is required");
	}

	@Test
	@DisplayName("Validation: Approved amount must be strictly greater than zero")
	void testCreateSettlement_InvalidAmount() {
		Settlement sNull = new Settlement();
		sNull.setClaimId(1L);
		assertThatThrownBy(() -> settlementService.createSettlement(sNull))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Approved amount must be greater than zero");

		Settlement sZero = new Settlement();
		sZero.setClaimId(1L);
		sZero.setApprovedAmount(BigDecimal.ZERO);
		assertThatThrownBy(() -> settlementService.createSettlement(sZero))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Approved amount must be greater than zero");

		Settlement sNegative = new Settlement();
		sNegative.setClaimId(1L);
		sNegative.setApprovedAmount(new BigDecimal("-100.00"));
		assertThatThrownBy(() -> settlementService.createSettlement(sNegative))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Approved amount must be greater than zero");
	}

	@Test
	@DisplayName("Defaulting: Missing payment status defaults to PENDING")
	void testCreateSettlement_DefaultStatusPending() {
		Settlement s = new Settlement();
		s.setClaimId(10L);
		s.setApprovedAmount(new BigDecimal("4500.00"));
		s.setPaymentStatus(null);

		when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> inv.getArgument(0));

		Settlement saved = settlementService.createSettlement(s);
		assertThat(saved.getPaymentStatus()).isEqualTo("PENDING");
		assertThat(saved.getApprovedAmount()).isEqualByComparingTo("4500.00");
	}

	@Test
	@DisplayName("Payout: Executing pay on PENDING settlement transitions status to PAID")
	void testPay_PendingSettlementTransitionsToPaid() {
		Settlement s = new Settlement();
		s.setSettlementId(1L);
		s.setClaimId(10L);
		s.setApprovedAmount(new BigDecimal("4500.00"));
		s.setPaymentStatus("PENDING");

		when(settlementRepository.findById(1L)).thenReturn(Optional.of(s));
		when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> inv.getArgument(0));

		Map<String, Object> result = settlementService.pay(1L);

		assertThat(result.get("status")).isEqualTo("success");
		assertThat(result.get("message").toString()).contains("Payout of 4500.00 executed for claim 10");
		assertThat(s.getPaymentStatus()).isEqualTo("PAID");
		verify(settlementRepository).save(s);
	}

	@Test
	@DisplayName("Idempotency: Executing pay on already PAID settlement is rejected (Duplicate protection)")
	void testPay_AlreadyPaidRejected() {
		Settlement s = new Settlement();
		s.setSettlementId(2L);
		s.setPaymentStatus("PAID");

		when(settlementRepository.findById(2L)).thenReturn(Optional.of(s));

		Map<String, Object> result = settlementService.pay(2L);

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(result.get("message").toString()).contains("Settlement is not PENDING (current status: PAID)");
	}

	@Test
	@DisplayName("Payout: Executing pay on non-existent settlement returns 404 error")
	void testPay_NotFound() {
		when(settlementRepository.findById(99L)).thenReturn(Optional.empty());

		Map<String, Object> result = settlementService.pay(99L);

		assertThat(result.get("status")).isEqualTo("error");
		assertThat(result.get("message").toString()).contains("Settlement 99 not found");
	}
}
