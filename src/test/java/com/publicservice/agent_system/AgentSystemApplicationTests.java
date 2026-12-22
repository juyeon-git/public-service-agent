package com.publicservice.agent_system;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 스프링 전체를 띄워 보는 테스트. 실제 DB가 필요하므로
 * DB 환경 변수(DB_USERNAME)가 있을 때만 실행하고, 없으면 건너뛴다.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "DB_USERNAME", matches = ".+")
class AgentSystemApplicationTests {

	@Test
	void contextLoads() {
	}

}
