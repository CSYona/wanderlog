package com.wanderlog;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
    "gemini.api.key=test-only",
    "geoapify.api.key=test-only"
})
class WanderlogApplicationTests {

    @Test
    void contextLoads() {
    }

}