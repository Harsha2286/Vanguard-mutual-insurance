package vanguard.auth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import vanguard.auth.service.AuthService;

class AuthControllerTest {

	private MockMvc mockMvc;
	private AuthService authService;

	@BeforeEach
	void setUp() {
		authService = mock(AuthService.class);
		AuthController controller = new AuthController(authService);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	@Test
	void testRegister_Success_Returns201() throws Exception {
		when(authService.register("holder1", "pass123", "POLICYHOLDER"))
				.thenReturn(Map.of("status", "success", "message", "User registered successfully"));

		mockMvc.perform(post("/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"holder1\",\"password\":\"pass123\",\"role\":\"POLICYHOLDER\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("success"))
				.andExpect(jsonPath("$.message").value("User registered successfully"));
	}

	@Test
	void testRegister_DuplicateUsername_Returns400() throws Exception {
		when(authService.register("holder1", "pass123", "POLICYHOLDER"))
				.thenReturn(Map.of("status", "error", "message", "Username already exists"));

		mockMvc.perform(post("/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"holder1\",\"password\":\"pass123\",\"role\":\"POLICYHOLDER\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"))
				.andExpect(jsonPath("$.message").value("Username already exists"));
	}

	@Test
	void testRegister_MissingUsername_Returns400() throws Exception {
		mockMvc.perform(post("/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"password\":\"pass123\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"));
	}

	@Test
	void testLogin_Success_Returns200() throws Exception {
		when(authService.login("admin1", "adminpass"))
				.thenReturn(Map.of("status", "success", "token", "mock-jwt", "role", "ADMIN"));

		mockMvc.perform(post("/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"admin1\",\"password\":\"adminpass\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("success"))
				.andExpect(jsonPath("$.token").value("mock-jwt"))
				.andExpect(jsonPath("$.role").value("ADMIN"));
	}

	@Test
	void testLogin_BadCredentials_Returns401() throws Exception {
		when(authService.login("admin1", "wrongpass"))
				.thenReturn(Map.of("status", "error", "message", "Invalid credentials"));

		mockMvc.perform(post("/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"admin1\",\"password\":\"wrongpass\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value("error"))
				.andExpect(jsonPath("$.message").value("Invalid credentials"));
	}

	@Test
	void testLogin_MissingCredentials_Returns400() throws Exception {
		mockMvc.perform(post("/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("error"));
	}
}
