package com.clinic.c46.clinical;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@Disabled("Needs Postgres and Axon Server; start the stack with docker compose until CI runs it")
@SpringBootTest
class ClinicalServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
