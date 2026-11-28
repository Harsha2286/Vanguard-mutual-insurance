package vanguard.claim.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
public class RestTemplateConfig {

	// @LoadBalanced resolves logical names like http://POLICY-SERVICE/...
	// to a real instance address chosen from the Eureka registry, spreading
	// calls across every instance registered under that name.
	@Bean
	@LoadBalanced
	RestTemplate loadBalancedRestTemplate() {
		return new RestTemplate();
	}
}
