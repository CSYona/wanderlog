package com.wanderlog.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;

import com.wanderlog.dto.PlaceResponseDto;
import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.ItineraryRules.Item;
import com.wanderlog.util.StyleCategoryMapper;

@Service
public class TripPlanner {
    private record City(String name, double lat, double lon) {}
    private static final Map<String, City> CITIES = Map.of(
            "Tokyo", new City("도쿄", 35.6812, 139.7671),
            "Osaka", new City("오사카", 34.6937, 135.5023),
            "Kyoto", new City("교토", 35.0116, 135.7681),
            "Fukuoka", new City("후쿠오카", 33.5902, 130.4017),
            "Sapporo", new City("삿포로", 43.0618, 141.3545),
            "Nagoya", new City("나고야", 35.1815, 136.9066),
            "Kobe", new City("고베", 34.6901, 135.1956),
            "Yokohama", new City("요코하마", 35.4437, 139.6380),
            "Kamakura", new City("가마쿠라", 35.3192, 139.5467),
            "Naha", new City("나하", 26.2124, 127.6809));

    private final ItineraryService itinerary;
    private final PlaceService search;
    private final GeminiPlaceService recommendations;

    public TripPlanner(ItineraryService itinerary, PlaceService search, GeminiPlaceService recommendations) {
        this.itinerary = itinerary;
        this.search = search;
        this.recommendations = recommendations;
    }

    public String cityName(String city) {
        return CITIES.containsKey(city) ? CITIES.get(city).name() : null;
    }

    public void validate(TravelRequestDto request) {
        if (cityName(request.getDestination()) == null) {
            throw new IllegalArgumentException("목록에 있는 도시를 선택해 주세요.");
        }
        if (request.getStyles().size() > 8
                || request.getStyles().stream().anyMatch(s -> !StyleCategoryMapper.supports(s))
                || request.getStyles().stream().distinct().count() != request.getStyles().size()) {
            throw new IllegalArgumentException("여행 스타일을 목록에서 중복 없이 선택해 주세요.");
        }
        if (request.getStartDate().getYear() < 1
                || request.getStartDate().getYear() > 9999
                || request.getStartDate().plusDays(request.getDays() - 1L).getYear() > 9999) {
            throw new IllegalArgumentException("여행 날짜의 연도를 확인해 주세요.");
        }
    }

    // 다른 여행 조건으로 요청했을 때는 이전 도시의 결과를 섞지 않는다.
    public TripPlan create(TravelRequestDto request, TripPlan previous) {
        validate(request);
        TripPlan initial = previous != null && previous.sameRequest(request)
                ? previous : new TripPlan(request, List.of(), List.of(), false, false, null, null);
        return schedule(recommend(initial));
    }

    // B. 새 추천이 실패하면 마지막으로 성공한 추천과 일정을 유지한다.
    public TripPlan recommend(TripPlan previous) {
        var input = previous.request();
        var city = CITIES.get(input.getDestination());
        var places = previous.places();
        String error = null;
        try {
            var candidates = search.searchByTravelRequest(input, city.lat(), city.lon());
            var next = recommendations.recommendPlaces(input, candidates);
            if (next.isEmpty()) {
                error = "조건에 맞는 장소가 없어요. 다른 스타일을 추가해 보세요.";
            } else {
                places = List.copyOf(next);
            }
        } catch (ResourceAccessException ex) {
            error = "장소 검색 또는 추천 서비스와 연결하지 못했어요. 잠시 후 다시 시도해 주세요.";
        } catch (HttpStatusCodeException ex) {
            error = ex.getStatusCode().value() == 429
                    ? "장소 검색 또는 추천 요청 한도에 도달했어요. 잠시 후 다시 시도해 주세요."
                    : "장소 검색 또는 추천 서비스에서 오류가 발생했어요.";
        } catch (RuntimeException ex) {
            error = "장소 추천 결과를 확인하지 못했어요. 다시 시도해 주세요.";
        }
        if (error != null && !places.isEmpty()) error += " 이전 추천을 유지했어요.";
        boolean changed = !previous.items().isEmpty() && (previous.placesChanged()
                || !ids(places).equals(ids(previous.places())));
        return new TripPlan(input, places, previous.items(), previous.grounded(), changed,
                error, previous.scheduleError());
    }

    private Set<String> ids(List<PlaceResponseDto> places) {
        return places.stream().map(PlaceResponseDto::getPlaceId).collect(Collectors.toSet());
    }

    // A. 일정만 재생성할 때 장소 검색과 추천 API를 다시 호출하지 않는다.
    public TripPlan schedule(TripPlan previous) {
        String error;
        try {
            boolean withPlaces = !previous.places().isEmpty();
            List<Item> next = withPlaces
                    ? itinerary.generate(previous.request(), previous.places())
                    : itinerary.generate(previous.request());
            if (next == null || next.isEmpty()) throw new IllegalArgumentException("빈 일정이에요.");
            return new TripPlan(previous.request(), previous.places(), List.copyOf(next),
                    withPlaces, false, previous.placeError(), null);
        } catch (IllegalArgumentException ex) {
            error = "날짜, 시간 또는 장소 정보가 올바르지 않아요. 일정을 다시 만들어 주세요.";
        } catch (ItineraryService.GenerationFailure ex) {
            error = ex.getMessage();
        } catch (RuntimeException ex) {
            error = "일정을 만들지 못했어요. 잠시 후 다시 시도해 주세요.";
        }
        if (!previous.items().isEmpty()) error += " 이전 일정을 유지했어요.";
        return new TripPlan(previous.request(), previous.places(), previous.items(),
                previous.grounded(), previous.placesChanged(), previous.placeError(), error);
    }
}
