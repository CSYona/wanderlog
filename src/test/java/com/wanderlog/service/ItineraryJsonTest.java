package com.wanderlog.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.wanderlog.dto.PlaceResponseDto;

import tools.jackson.databind.json.JsonMapper;

// Gemini에 요청을 보내지 않고, 예시 응답으로 JSON 변환과 일정 검사를 확인한다.
class ItineraryJsonTest {

    private final ItineraryService service = new ItineraryService("", "gemini-3.1-flash-lite");
    private final ItineraryRules rules = new ItineraryRules(LocalDate.of(2027, 1, 1), 1);
    private final JsonMapper json = JsonMapper.builder().build();

    private static final String GOOD = """
            {"items":[{"date":"2027-01-01","time":"10:00","place":"도쿄역","activity":"산책"}]}
            """;

    // 일정 JSON을 Gemini 응답의 candidates → content → parts → text에 담는다.
    private String envelope(String text) {
        var content = Map.of("parts", List.of(Map.of("text", text)));
        var candidate = Map.of("finishReason", "STOP", "content", content);
        return json.writeValueAsString(Map.of("candidates", List.of(candidate)));
    }

    @Test
    void requestEscapesNewlinesAndQuotes() {
        String body = service.requestBody("도쿄\n\"맛집\"", rules.dates());
        assertDoesNotThrow(() -> {
            json.readValue(body, Object.class);
        });
    }

    @Test
    void validResponse() {
        var result = service.parseAndValidate(envelope(GOOD), rules);
        assertEquals("도쿄역", result.getFirst().place());
    }

    @Test
    void badResponses() {
        for (String text : List.of(
                "{}", "{", GOOD + "{}", "{\"items\":[]}",
                GOOD.replace("\"time\":\"10:00\",", ""),
                GOOD.replace("01-01", "01-02"),
                GOOD.replace("\"10:00\"", "1000"))) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.parseAndValidate(envelope(text), rules));
        }
        assertThrows(IllegalArgumentException.class,
                () -> service.parseAndValidate("{", rules));
        assertThrows(IllegalArgumentException.class,
                () -> service.parseAndValidate("{}", rules));
        assertThrows(IllegalArgumentException.class,
                () -> service.parseAndValidate(envelope(GOOD).replace("STOP", "MAX_TOKENS"), rules));
    }

    @Test
    void recommendedPlaceId() {
        // 추천 목록의 임시 ID인 P1을 도쿄역에 연결한다.
        var station = new PlaceResponseDto();
        station.setName("도쿄역");
        station.setPlaceId("geo-001");
        var allowed = Map.of("P1", station);

        String plan = """
                {"items":[{"date":"2027-01-01","time":"10:00","placeId":"P1","activity":"산책"}]}
                """;

        // 등록된 ID에 해당하는 장소명과 원래 ID가 복원되어야 한다.
        var item = service.parseAndValidate(envelope(plan), rules, allowed).getFirst();
        assertEquals("도쿄역", item.place());
        assertEquals("geo-001", item.placeId());

        // 추천 목록에 없는 P99를 받으면 예외가 발생해야 한다.
        String unknown = plan.replace("P1", "P99");
        var error = assertThrows(IllegalArgumentException.class,
                () -> service.parseAndValidate(envelope(unknown), rules, allowed));
        assertEquals("추천 목록에 없는 장소 ID예요.", error.getMessage());
    } // recommendedPlaceId 끝
} // ItineraryJsonTest 끝
