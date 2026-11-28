package vanguard.gateway.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import vanguard.gateway.service.GatewayService;

@RestController
public class GatewayController {

	private final GatewayService gatewayService;

	public GatewayController(GatewayService gatewayService) {
		this.gatewayService = gatewayService;
	}

	@GetMapping("/gateway/stats")
	public ResponseEntity<?> getLoadBalancerStats() {
		return ResponseEntity.ok(gatewayService.getLoadBalancerStats());
	}

	@RequestMapping(value = "/{service}/**", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
	public ResponseEntity<String> route(
			@PathVariable String service,
			HttpServletRequest request,
			@RequestHeader(value = "Authorization", required = false) String authorization) throws IOException {

		String fullPath = request.getRequestURI();
		String query = request.getQueryString();
		HttpMethod method = HttpMethod.valueOf(request.getMethod());

		String body = StreamUtils.copyToString(request.getInputStream(), StandardCharsets.UTF_8);

		return gatewayService.forwardRequest(method, service, fullPath, query, authorization, body.isBlank() ? null : body);
	}

	@RequestMapping(value = "/{service}", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH})
	public ResponseEntity<String> routeRoot(
			@PathVariable String service,
			HttpServletRequest request,
			@RequestHeader(value = "Authorization", required = false) String authorization) throws IOException {

		return route(service, request, authorization);
	}
}
