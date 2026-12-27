package com.anthony.engsoft.estimator;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
	"app.bootstrap-admin.username=test-admin",
	"app.bootstrap-admin.password=test-admin-password-123"
})
class AnthonyProjectEstimatorApplicationTests {

	@Test
	void contextLoads() {
	}

}
