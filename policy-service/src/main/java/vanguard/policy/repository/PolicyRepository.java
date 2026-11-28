package vanguard.policy.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import vanguard.policy.model.Policy;

public interface PolicyRepository extends JpaRepository<Policy, Long> {
}
