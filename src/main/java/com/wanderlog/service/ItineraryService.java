package com.wanderlog.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.wanderlog.dto.PlaceResponseDto;
import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.ItineraryRules.Item;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ItineraryService {
    private final String key;
    private final URI endpoint;
    private final JsonMapper json = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    public ItineraryService(@Value("${GEMINI_API_KEY:}") String key,
                            @Value("${gemini.api.model:gemini-3.1-flash-lite}") String model) {
        this.key = key.strip();
        this.endpoint = URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent");
    }

    // TravelController에서 @Valid와 hasErrors()를 통과한 뒤 호출한다.
    public List<Item> generate(TravelRequestDto dto) {
        if (key.isBlank()) {
            throw new IllegalStateException("Spring Boot 실행 설정에서 GEMINI_API_KEY를 확인해 주세요.");
        }
        ItineraryRules rules = new ItineraryRules(dto.getStartDate(), dto.getDays());
        String prompt = rules.buildPrompt(dto.getDestination(), dto.getPeople(),
                dto.getStyles(), dto.getBudgetJpy());
        String response = callGemini(requestBody(prompt, rules.dates()));
        return parseAndValidate(response, rules);
    }
    
    // 팀원 B가 추가한 코드
    // 기존 메서드(generate)를 유지하는 이유 : 추천 API 실패 시 기존 방식으로 일정을 생성할 수 있도록 하기 위해서
    public List<Item> generate(
            TravelRequestDto dto,
            List<PlaceResponseDto> recommendations) {

        if (key.isBlank()) {
            throw new IllegalStateException(
                    "GEMINI_API_KEY를 확인해 주세요.");
        }

        if (recommendations == null
                || recommendations.isEmpty()) {
            throw new IllegalArgumentException(
                    "추천 장소 목록이 비어 있습니다.");
        }

        // 기존 날짜 및 시간 검사 규칙 생성
        ItineraryRules rules = new ItineraryRules(
                dto.getStartDate(),
                dto.getDays());

        // 추천된 장소명을 추출
        List<String> placeNames = recommendations.stream()
                .filter(place -> place != null
                        && place.getName() != null
                        && !place.getName().isBlank())
                .map(PlaceResponseDto::getName)
                .distinct()
                .toList();

        if (placeNames.isEmpty()) {
            throw new IllegalArgumentException(
                    "유효한 추천 장소가 없습니다.");
        }

        // 추천 장소 목록을 JSON으로 변환
        String recommendedPlacesJson =
                json.writeValueAsString(recommendations);

        // 여행 조건과 추천 장소를 포함한 프롬프트 생성
        String prompt = rules.buildPrompt(
                dto.getDestination(),
                dto.getPeople(),
                dto.getStyles(),
                dto.getBudgetJpy(),
                recommendedPlacesJson);

        // Gemini API 호출
        String response = callGemini(
                requestBody(prompt, rules.dates()));

        // 기존 날짜 및 시간 유효성 검사
        List<Item> items =
                parseAndValidate(response, rules);

        // 추천 장소 목록에 존재하는지 추가 검사
        rules.validateRecommendedPlaces(
                items, new HashSet<>(placeNames));

        return items;
    }

    // JSON을 문자열로 이어 붙이지 않고 직렬화한다. 날짜는 허용 목록으로 한 번 더 제한한다.
    String requestBody(String prompt, List<String> dates) {
        var string = Map.of("type", "string");
        var itemSchema = Map.of(
                "type", "object",
                "properties", Map.of("date", Map.of("type", "string", "enum", dates),
                                     "time", string, "place", string, "activity", string),
                "required", List.of("date", "time", "place", "activity"));
        var schema = Map.of(
                "type", "object",
                "properties", Map.of("items", Map.of("type", "array", "items", itemSchema)),
                "required", List.of("items"));
        var content = Map.of("role", "user", "parts", List.of(Map.of("text", prompt)));
        var config = Map.of("responseMimeType", "application/json", "responseJsonSchema", schema);
        return json.writeValueAsString(Map.of("contents", List.of(content), "generationConfig", config));
    }

    private String callGemini(String body) {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("x-goog-api-key", key)
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429) {
                throw new IllegalStateException("Gemini 요청 한도에 도달했어요. 잠시 후 다시 시도해 주세요.");
            }
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Gemini 호출에 실패했어요. HTTP " + response.statusCode());
            }
            return response.body();
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Gemini 요청 설정을 확인해 주세요.");
        } catch (HttpTimeoutException e) {
            throw new IllegalStateException("일정 생성 시간이 초과됐어요. 다시 시도해 주세요.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("일정 생성이 중단됐어요.", e);
        } catch (IOException e) {
            throw new IllegalStateException("Gemini에 연결할 수 없어요. 네트워크를 확인해 주세요.", e);
        }
    }

    // 첫 번째 JSON은 Gemini 응답, 그 안의 text가 두 번째 JSON인 실제 일정이다.
    List<Item> parseAndValidate(String response, ItineraryRules rules) {
        try {
            var root = object(json.readValue(response, Object.class));
            if (!(root.get("candidates") instanceof List<?> candidates) || candidates.isEmpty()) {
                throw new IllegalArgumentException("Gemini가 일정을 반환하지 않았어요.");
            }
            var candidate = object(candidates.getFirst());
            if (!"STOP".equals(candidate.get("finishReason"))) {
                throw new IllegalArgumentException("일정 생성이 끝나지 않았어요.");
            }
            var content = object(candidate.get("content"));
            if (!(content.get("parts") instanceof List<?> parts)) {
                throw new IllegalArgumentException("응답에 일정 본문이 없어요.");
            }
            StringBuilder text = new StringBuilder();
            for (Object value : parts) {
                var part = object(value);
                if (!Boolean.TRUE.equals(part.get("thought")) && part.get("text") instanceof String s) {
                    text.append(s);
                }
            }
            if (text.toString().isBlank()) throw new IllegalArgumentException("일정 본문이 비어 있어요.");
            var plan = object(json.readValue(text.toString(), Object.class));
            if (!(plan.get("items") instanceof List<?> rows)) {
                throw new IllegalArgumentException("응답에 items 배열이 없어요.");
            }
            List<Item> items = new ArrayList<>();
            for (Object row : rows) {
                var fields = object(row);
                items.add(new Item(field(fields, "date"), field(fields, "time"),
                                   field(fields, "place"), field(fields, "activity")));
            }
            return rules.validate(items);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("일정 JSON을 읽을 수 없어요.", e);
        }
    }

    private static Map<?, ?> object(Object value) {
        if (value instanceof Map<?, ?> map) return map;
        throw new IllegalArgumentException("일정 응답 구조가 올바르지 않아요.");
    }

    private static String field(Map<?, ?> fields, String key) {
        return fields.get(key) instanceof String text ? text : null;
    }
}
