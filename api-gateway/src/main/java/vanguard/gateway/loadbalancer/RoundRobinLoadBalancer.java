package vanguard.gateway.loadbalancer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.stereotype.Component;

@Component
public class RoundRobinLoadBalancer implements LoadBalancer {

	private final ConcurrentMap<String, AtomicInteger> serviceCounters = new ConcurrentHashMap<>();
	private final ConcurrentMap<String, AtomicLong> instanceRequestCounts = new ConcurrentHashMap<>();
	private final ConcurrentMap<String, AtomicLong> serviceTotalRequests = new ConcurrentHashMap<>();

	@Override
	public ServiceInstance choose(String serviceId, List<ServiceInstance> instances) {
		if (instances == null || instances.isEmpty()) {
			return null;
		}

		String normalizedKey = serviceId != null ? serviceId.toUpperCase() : "UNKNOWN";
		serviceTotalRequests.computeIfAbsent(normalizedKey, k -> new AtomicLong(0)).incrementAndGet();

		if (instances.size() == 1) {
			ServiceInstance single = instances.get(0);
			recordInstanceHit(normalizedKey, single);
			return single;
		}

		AtomicInteger counter = serviceCounters.computeIfAbsent(normalizedKey, k -> new AtomicInteger(0));
		int index = Math.abs(counter.getAndIncrement() % instances.size());
		ServiceInstance selected = instances.get(index);
		recordInstanceHit(normalizedKey, selected);
		return selected;
	}

	private void recordInstanceHit(String serviceId, ServiceInstance instance) {
		String instanceKey = serviceId + "::" + instance.getUri().toString();
		instanceRequestCounts.computeIfAbsent(instanceKey, k -> new AtomicLong(0)).incrementAndGet();
	}

	@Override
	public Map<String, Object> getStats() {
		Map<String, Object> stats = new LinkedHashMap<>();
		stats.put("strategy", "Round-Robin");

		Map<String, Object> servicesStats = new LinkedHashMap<>();
		for (Map.Entry<String, AtomicLong> entry : serviceTotalRequests.entrySet()) {
			String service = entry.getKey();
			long total = entry.getValue().get();

			Map<String, Object> serviceDetail = new LinkedHashMap<>();
			serviceDetail.put("totalRoutedRequests", total);

			List<Map<String, Object>> instanceBreakdown = new ArrayList<>();
			for (Map.Entry<String, AtomicLong> instEntry : instanceRequestCounts.entrySet()) {
				if (instEntry.getKey().startsWith(service + "::")) {
					String uri = instEntry.getKey().substring((service + "::").length());
					long count = instEntry.getValue().get();
					double percent = total > 0 ? (count * 100.0) / total : 0.0;

					Map<String, Object> instMap = new LinkedHashMap<>();
					instMap.put("uri", uri);
					instMap.put("requestsServed", count);
					instMap.put("trafficShare", String.format("%.1f%%", percent));
					instanceBreakdown.add(instMap);
				}
			}
			serviceDetail.put("instances", instanceBreakdown);
			servicesStats.put(service, serviceDetail);
		}

		stats.put("services", servicesStats);
		return Collections.unmodifiableMap(stats);
	}
}
