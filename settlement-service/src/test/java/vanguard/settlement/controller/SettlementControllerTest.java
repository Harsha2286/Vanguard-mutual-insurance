package vanguard.settlement.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import vanguard.settlement.model.Settlement;
import vanguard.settlement.service.SettlementService;

class SettlementControllerTest {

	private MockMvc mockMvc;
	private SettlementService settlementService;

	@BeforeEach
	void setUp() {
		settlementService = mock(SettlementService.class);
		SettlementController controller = new SettlementController(settlementService);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	@Test
	void testCreateSettlement_Success_Returns201() throws Exception {
		Settlement s = new Settlement();
		s.setSettlementId(1L);
		s.setClaimId(10L);
		s.setApprovedAmount(new BigDecimal("3500.00"));
		s.setPaymentStatus("PENDING");

		when(settlementService.createSettlement(any(Settlement.class))).thenReturn(s);

		mockMvc.perform(post("/settlements")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"claimId\":10,\"approvedAmount\":3500.00}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.settlementId").value(1))
				.andExpect(jsonPath("$.claimId").value(10))
				.andExpect(jsonPath("$.paymentStatus").value("PENDING"));
	}

	@Test
	void testCreateSettlement_ValidationFailure_Returns400() throws Exception {
		when(settlementService.createSettlement(any(Settlement.class)))
				.thenThrow(new IllegalArgumentException("Claim ID is required"));

		mockMvc.perform(post("/settlements")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"approvedAmount\":3500.00}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"))
				.andExpect(jsonPath("$.message").value("Claim ID is required"));
	}

	@Test
	void testGetAllSettlements_Returns200() throws Exception {
		Settlement s = new Settlement();
		s.setSettlementId(1L);
		when(settlementService.getAllSettlements()).thenReturn(List.of(s));

		mockMvc.perform(get("/settlements"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].settlementId").value(1));
	}

	@Test
	void testGetSettlementById_Found_Returns200() throws Exception {
		Settlement s = new Settlement();
		s.setSettlementId(1L);
		s.setPaymentStatus("PENDING");
		when(settlementService.getSettlementById(1L)).thenReturn(Optional.of(s));

		mockMvc.perform(get("/settlements/1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.settlementId").value(1))
				.andExpect(jsonPath("$.paymentStatus").value("PENDING"));
	}

	@Test
	void testGetSettlementById_NotFound_Returns404() throws Exception {
		when(settlementService.getSettlementById(99L)).thenReturn(Optional.empty());

		mockMvc.perform(get("/settlements/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value("error"));
	}

	@Test
	void testPay_Success_Returns200() throws Exception {
		when(settlementService.pay(1L))
				.thenReturn(Map.of("status", "success", "message", "Payout executed"));

		mockMvc.perform(post("/settlements/1/pay"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("success"));
	}

	@Test
	void testPay_AlreadyPaid_Returns400() throws Exception {
		when(settlementService.pay(1L))
				.thenReturn(Map.of("status", "error", "message", "Settlement is not PENDING (current status: PAID)"));

		mockMvc.perform(post("/settlements/1/pay"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"));
	}

	@Test
	void testPay_NotFound_Returns404() throws Exception {
		when(settlementService.pay(99L))
				.thenReturn(Map.of("status", "error", "message", "Settlement 99 not found"));

		mockMvc.perform(post("/settlements/99/pay"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value("error"));
	}
}
