package vanguard.gateway.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import vanguard.gateway.loadbalancer.LoadBalancer;
import vanguard.gateway.loadbalancer.RoundRobinLoadBalancer;

@Service
public class GatewayService {

	private static final Map<String, String> SERVICE_MAPPING = Map.of(
			"auth", "AUTH-SERVICE",
			"policies", "POLICY-SERVICE",
			"claims", "CLAIM-SERVICE",
			"settlements", "SETTLEMENT-SERVICE"
	);

	private final DiscoveryClient discoveryClient;
	private final RestClient restClient;
	private final LoadBalancer loadBalancer;

	@Autowired
	public GatewayService(DiscoveryClient discoveryClient, LoadBalancer loadBalancer) {
		this.discoveryClient = discoveryClient;
		this.restClient = RestClient.create();
		this.loadBalancer = loadBalancer != null ? loadBalancer : new RoundRobinLoadBalancer();
	}

	public GatewayService(DiscoveryClient discoveryClient) {
		this(discoveryClient, new RoundRobinLoadBalancer());
	}

	public GatewayService(DiscoveryClient discoveryClient, RestClient restClient) {
		this.discoveryClient = discoveryClient;
		this.restClient = restClient;
		this.loadBalancer = new RoundRobinLoadBalancer();
	}

	public GatewayService(DiscoveryClient discoveryClient, RestClient restClient, LoadBalancer loadBalancer) {
		this.discoveryClient = discoveryClient;
		this.restClient = restClient;
		this.loadBalancer = loadBalancer != null ? loadBalancer : new RoundRobinLoadBalancer();
	}

	/**
	 * Resolves the service name to Eureka registered instances, load balances
	 * across healthy instances, and forwards the request transparently with secure headers.
	 */
	public ResponseEntity<String> forwardRequest(HttpMethod method, String routePrefix, String path, String query,
			String authorization, String body) {

		String eurekaServiceName = resolveServiceName(routePrefix);
		List<ServiceInstance> instances = discoveryClient.getInstances(eurekaServiceName);

		if (instances == null || instances.isEmpty()) {
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"status\":\"error\",\"message\":\"Service " + eurekaServiceName + " is currently unavailable\"}");
		}

		ServiceInstance instance = loadBalancer.choose(eurekaServiceName, instances);
		if (instance == null) {
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"status\":\"error\",\"message\":\"No instance chosen by Load Balancer for " + eurekaServiceName + "\"}");
		}

		// Calculate target downstream path
		String targetPath = path;
		if (path.startsWith("/" + eurekaServiceName)) {
			targetPath = path.substring(("/" + eurekaServiceName).length());
		}

		String url = instance.getUri().toString() + targetPath + (query != null && !query.isBlank() ? "?" + query : "");

		try {
			RestClient.RequestBodySpec spec = restClient
					.method(method)
					.uri(url)
					.headers(headers -> {
						if (authorization != null && !authorization.isBlank()) {
							headers.set("Authorization", authorization);
						}
					});

			if (body != null && !body.isBlank()) {
				spec.contentType(MediaType.APPLICATION_JSON).body(body);
			}

			return spec.exchange((clientRequest, clientResponse) -> {
				Objects.requireNonNull(clientRequest);
				String responseBody = StreamUtils.copyToString(clientResponse.getBody(), StandardCharsets.UTF_8);
				return ResponseEntity.status(clientResponse.getStatusCode())
						.headers(h -> {
							if (clientResponse.getHeaders().getContentType() != null) {
								h.setContentType(clientResponse.getHeaders().getContentType());
							} else {
								h.setContentType(MediaType.APPLICATION_JSON);
							}
							h.set("X-Forwarded-Instance", instance.getUri().toString());
							h.set("X-Load-Balancer", "RoundRobin");
						})
						.body(responseBody);
			});
		} catch (ResourceAccessException e) {
			return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"status\":\"error\",\"message\":\"Downstream service unreachable: " + e.getMessage() + "\"}");
		} catch (Exception e) {
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"status\":\"error\",\"message\":\"Gateway forwarding error: " + e.getMessage() + "\"}");
		}
	}

	public Map<String, Object> getLoadBalancerStats() {
		return loadBalancer.getStats();
	}

	public String resolveServiceName(String routePrefix) {
		if (routePrefix == null) {
			return "";
		}
		String lower = routePrefix.toLowerCase();
		if (SERVICE_MAPPING.containsKey(lower)) {
			return SERVICE_MAPPING.get(lower);
		}
		return routePrefix.toUpperCase();
	}
}
