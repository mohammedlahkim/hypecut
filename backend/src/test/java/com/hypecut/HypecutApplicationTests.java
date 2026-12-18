package com.hypecut;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, SignedInTestAccount.class})
class HypecutApplicationTests {

    @Autowired
    private MockMvcTester mockMvc;

    @Test
    void contextLoads() {
        // Fails if the Spring application context cannot start
        // (bad configuration, missing bean, circular dependency...).
    }

    @Test
    void healthEndpointReportsUp() {
        assertThat(mockMvc.get().uri("/actuator/health"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("UP");
    }

    @Test
    void healthEndpointReportsDatabaseAndRedisUp() {
        var health = assertThat(mockMvc.get().uri("/actuator/health")).bodyJson();
        health.extractingPath("$.components.db.status").isEqualTo("UP");
        health.extractingPath("$.components.redis.status").isEqualTo("UP");
    }
}
