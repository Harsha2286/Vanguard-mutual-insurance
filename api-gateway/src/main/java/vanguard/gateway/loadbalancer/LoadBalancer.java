package vanguard.gateway.loadbalancer;

import java.util.List;
import java.util.Map;

import org.springframework.cloud.client.ServiceInstance;

public interface LoadBalancer {

	/**
	 * Selects an instance from the available list according to the load balancing algorithm.
	 *
	 * @param serviceId logical service name (e.g. "POLICY-SERVICE")
	 * @param instances list of healthy instances registered in Eureka
	 * @return the selected ServiceInstance, or null if instances is empty
	 */
	ServiceInstance choose(String serviceId, List<ServiceInstance> instances);

	/**
	 * Returns current load balancer runtime metrics (total requests, per-instance distribution).
	 */
	Map<String, Object> getStats();
}
