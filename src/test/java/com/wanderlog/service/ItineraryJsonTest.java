package com.wanderlog.service;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.wanderlog.service.ItineraryRules;
import com.wanderlog.service.ItineraryService;

import tools.jackson.databind.json.JsonMapper;

// 실제 HTTP 요청 없이 Spring Boot 프로젝트의 Jackson으로 응답 두 겹을 검사한다.
class ItineraryJsonTest {
    private final ItineraryService service = new ItineraryService("", "gemini-3.1-flash-lite");
    private final ItineraryRules rules = new ItineraryRules(LocalDate.of(2027, 1, 1), 1);
    private final JsonMapper json = JsonMapper.builder().build();
    private static final String GOOD = """
            {"items":[{"date":"2027-01-01","time":"10:00","place":"도쿄역","activity":"산책"}]}
            """;

    private String envelope(String text) {
        var content = Map.of("parts", List.of(Map.of("text", text)));
        var candidate = Map.of("finishReason", "STOP", "content", content);
        return json.writeValueAsString(Map.of("candidates", List.of(candidate)));
    }

    @Test void requestEscapesNewlinesAndQuotes() {
        String body = service.requestBody("도쿄\n\"맛집\"", rules.dates());
        assertDoesNotThrow(() -> { json.readValue(body, Object.class); });
    }

    @Test void validResponse() {
        var result = service.parseAndValidate(envelope(GOOD), rules);
        assertEquals("도쿄역", result.getFirst().place());
    }

    @Test void badResponses() {
        for (String text : List.of("{}", "{", GOOD + "{}", "{\"items\":[]}",
                GOOD.replace("\"time\":\"10:00\",", ""), GOOD.replace("01-01","01-02"),
                GOOD.replace("\"10:00\"", "1000"))) {
            assertThrows(IllegalArgumentException.class, () -> service.parseAndValidate(envelope(text), rules));
        }
        assertThrows(IllegalArgumentException.class, () -> service.parseAndValidate("{", rules));
        assertThrows(IllegalArgumentException.class, () -> service.parseAndValidate("{}", rules));
        assertThrows(IllegalArgumentException.class, () ->
                service.parseAndValidate(envelope(GOOD).replace("STOP", "MAX_TOKENS"), rules));
    }
}
