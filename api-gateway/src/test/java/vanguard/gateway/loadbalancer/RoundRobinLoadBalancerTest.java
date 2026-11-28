package vanguard.gateway.loadbalancer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;

class RoundRobinLoadBalancerTest {

	private RoundRobinLoadBalancer loadBalancer;

	@BeforeEach
	void setUp() {
		loadBalancer = new RoundRobinLoadBalancer();
	}

	@Test
	void testChoose_NullOrEmptyInstances_ReturnsNull() {
		assertNull(loadBalancer.choose("POLICY-SERVICE", null));
		assertNull(loadBalancer.choose("POLICY-SERVICE", Collections.emptyList()));
	}

	@Test
	void testChoose_SingleInstance_AlwaysReturnsSameInstance() {
		ServiceInstance inst = new DefaultServiceInstance("policy-1", "POLICY-SERVICE", "localhost", 8082, false);
		ServiceInstance chosen1 = loadBalancer.choose("POLICY-SERVICE", List.of(inst));
		ServiceInstance chosen2 = loadBalancer.choose("POLICY-SERVICE", List.of(inst));

		assertEquals(inst, chosen1);
		assertEquals(inst, chosen2);
	}

	@Test
	void testChoose_MultipleInstances_DistributesRoundRobin() {
		ServiceInstance inst1 = new DefaultServiceInstance("policy-1", "POLICY-SERVICE", "10.0.0.1", 8082, false);
		ServiceInstance inst2 = new DefaultServiceInstance("policy-2", "POLICY-SERVICE", "10.0.0.2", 8082, false);
		List<ServiceInstance> instances = List.of(inst1, inst2);

		ServiceInstance first = loadBalancer.choose("POLICY-SERVICE", instances);
		ServiceInstance second = loadBalancer.choose("POLICY-SERVICE", instances);
		ServiceInstance third = loadBalancer.choose("POLICY-SERVICE", instances);
		ServiceInstance fourth = loadBalancer.choose("POLICY-SERVICE", instances);

		assertEquals(inst1, first);
		assertEquals(inst2, second);
		assertEquals(inst1, third);
		assertEquals(inst2, fourth);
	}

	@Test
	void testStats_RecordsMetricsCorrectly() {
		ServiceInstance inst1 = new DefaultServiceInstance("policy-1", "POLICY-SERVICE", "localhost", 8082, false);
		ServiceInstance inst2 = new DefaultServiceInstance("policy-2", "POLICY-SERVICE", "localhost", 8092, false);
		List<ServiceInstance> instances = List.of(inst1, inst2);

		loadBalancer.choose("POLICY-SERVICE", instances);
		loadBalancer.choose("POLICY-SERVICE", instances);

		Map<String, Object> stats = loadBalancer.getStats();
		assertNotNull(stats);
		assertEquals("Round-Robin", stats.get("strategy"));

		@SuppressWarnings("unchecked")
		Map<String, Object> services = (Map<String, Object>) stats.get("services");
		assertNotNull(services);

		@SuppressWarnings("unchecked")
		Map<String, Object> policyStats = (Map<String, Object>) services.get("POLICY-SERVICE");
		assertNotNull(policyStats);
		assertEquals(2L, policyStats.get("totalRoutedRequests"));
	}
}
