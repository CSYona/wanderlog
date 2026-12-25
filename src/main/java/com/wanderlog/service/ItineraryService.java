package com.wanderlog.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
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

    // 외부 오류의 상세 응답이나 키를 화면에 표시하지 않는다.
    public static class GenerationFailure extends IllegalStateException {
        public GenerationFailure(String message) { super(message); }
    }

    @Autowired
    public ItineraryService(@Value("${gemini.api.key:${GEMINI_API_KEY:}}") String key,
                            @Value("${gemini.api.model:gemini-3.1-flash-lite}") String model,
                            @Value("${gemini.api.url:https://generativelanguage.googleapis.com/v1beta/models}") String url) {
        this.key = key.strip();
        this.endpoint = URI.create(url + "/" + model + ":generateContent");
    }

    ItineraryService(String key, String model) {
        this(key, model, "https://generativelanguage.googleapis.com/v1beta/models");
    }

    // 추천 실패 시에는 이전과 같이 일반 일정 생성이 가능하다.
    public List<Item> generate(TravelRequestDto dto) {
        return generate(dto, List.of());
    }

    public List<Item> generate(TravelRequestDto dto, List<PlaceResponseDto> recommendations) {
        if (key.isBlank()) throw new GenerationFailure("일정 생성 서비스의 연결 설정을 확인해 주세요.");
        ItineraryRules rules = new ItineraryRules(dto.getStartDate(), dto.getDays());
        var allowed = new LinkedHashMap<String, PlaceResponseDto>();
        var choices = new ArrayList<Choice>();
        for (var place : recommendations) {
            if (place == null || place.getPlaceId() == null || place.getPlaceId().isBlank()
                    || place.getName() == null || place.getName().isBlank()) {
                throw new IllegalArgumentException("장소 ID 또는 이름이 없어요.");
            }
            String id = "P" + (allowed.size() + 1);
            allowed.put(id, place);
            choices.add(new Choice(id, place.getName(), place.getLatitude(), place.getLongitude(),
                    place.getRecommendedStyle(), place.getReason()));
        }
        String prompt = allowed.isEmpty()
                ? rules.buildPrompt(dto.getDestination(), dto.getPeople(), dto.getStyles(), dto.getBudgetJpy())
                : rules.buildPrompt(dto.getDestination(), dto.getPeople(), dto.getStyles(), dto.getBudgetJpy(),
                        json.writeValueAsString(choices));
        String reply = callGemini(requestBody(prompt, rules.dates(), List.copyOf(allowed.keySet())));
        return parseAndValidate(reply, rules, allowed);
    }

    private record Choice(String placeId, String name, Double latitude, Double longitude,
                          String style, String reason) {}

    String requestBody(String prompt, List<String> dates) {
        return requestBody(prompt, dates, List.of());
    }

    String requestBody(String prompt, List<String> dates, List<String> ids) {
        String field = ids.isEmpty() ? "place" : "placeId";
        var string = Map.of("type", "string");
        var placeSchema = ids.isEmpty() ? string : Map.of("type", "string", "enum", ids);
        var itemSchema = Map.of(
                "type", "object",
                "properties", Map.of("date", Map.of("type", "string", "enum", dates),
                                     "time", string, field, placeSchema, "activity", string),
                "required", List.of("date", "time", field, "activity"));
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
                throw new GenerationFailure("Gemini 요청 한도에 도달했어요. 잠시 후 다시 시도해 주세요.");
            }
            if (response.statusCode() != 200) {
                throw new GenerationFailure("Gemini 호출에 실패했어요. HTTP " + response.statusCode());
            }
            return response.body();
        } catch (IllegalArgumentException e) {
            throw new GenerationFailure("Gemini 요청 설정을 확인해 주세요.");
        } catch (HttpTimeoutException e) {
            throw new GenerationFailure("일정 생성 시간이 초과됐어요. 다시 시도해 주세요.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GenerationFailure("일정 생성이 중단됐어요.");
        } catch (IOException e) {
            throw new GenerationFailure("Gemini에 연결할 수 없어요. 네트워크를 확인해 주세요.");
        }
    }

    // 첫 번째 JSON은 Gemini 응답, 그 안의 text가 두 번째 JSON인 실제 일정이다.
    List<Item> parseAndValidate(String response, ItineraryRules rules) {
        return parseAndValidate(response, rules, Map.of());
    }

    List<Item> parseAndValidate(String response, ItineraryRules rules,
                                Map<String, PlaceResponseDto> allowed) {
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
                String date = field(fields, "date");
                String time = field(fields, "time");
                String activity = field(fields, "activity");
                if (allowed.isEmpty()) {
                    items.add(new Item(date, time, field(fields, "place"), activity));
                } else {
                    String ref = field(fields, "placeId");
                    PlaceResponseDto place = ref == null ? null : allowed.get(ref);
                    if (place == null) throw new IllegalArgumentException("추천 목록에 없는 장소 ID예요.");
                    items.add(new Item(date, time, place.getName(), activity, place.getPlaceId()));
                }
            }
            var sorted = rules.validate(items);
            if (!allowed.isEmpty() && items.stream().map(Item::placeId).distinct().count()
                    < Math.min(rules.dates().size(), allowed.size())) {
                throw new IllegalArgumentException("여러 날의 일정이 한 장소에 치우쳤어요.");
            }
            return sorted;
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
