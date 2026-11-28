package vanguard.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import vanguard.auth.model.User;

public interface UserRepository extends JpaRepository<User, Long> {

	User findByUsername(String username);

	boolean existsByUsername(String username);
}
