package vanguard.auth.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class UserTest {

	@Test
	void testGettersAndSetters() {
		User user = new User();
		user.setId(10L);
		user.setUsername("testuser");
		user.setPassword("secret");
		user.setRole("ADMIN");

		assertEquals(10L, user.getId());
		assertEquals("testuser", user.getUsername());
		assertEquals("secret", user.getPassword());
		assertEquals("ADMIN", user.getRole());
	}
}
