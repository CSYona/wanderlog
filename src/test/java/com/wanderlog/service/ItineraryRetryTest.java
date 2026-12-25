package com.wanderlog.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.wanderlog.controller.PlanSession;
import com.wanderlog.dto.PlaceResponseDto;
import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.ItineraryRules.Item;

// 외부 API를 호출하지 않고 일정 재생성, 오류 처리, 세션 동작을 확인한다.
class ItineraryRetryTest {
    private final TravelRequestDto request = new TravelRequestDto();
    private final PlaceResponseDto tower = new PlaceResponseDto();
    private final Item morning = new Item("2027-01-01", "10:00", "도쿄 타워", "전망대 관람", "tower-1");
    private final Item evening = new Item("2027-01-01", "19:00", "도쿄 타워", "야경 촬영", "tower-1");
    private final TripPlan original;
    private final TripPlanner planner;
    private List<Item> next = List.of(evening);
    private int calls;

    ItineraryRetryTest() {
        request.setDestination("Tokyo");
        request.setStartDate(LocalDate.of(2027, 1, 1));
        request.setDays(1);
        request.setPeople(2);
        request.setStyles(List.of("photo"));
        tower.setPlaceId("tower-1");
        tower.setName("도쿄 타워");
        original = new TripPlan(request, List.of(tower), List.of(morning), true, false, null, null);

        // API 응답만 흉내 내고 사용자가 구현한 날짜, 시간, 장소 검사는 그대로 실행한다.
        var ai = new ItineraryService("", "test") {
            @Override
            public List<Item> generate(TravelRequestDto input, List<PlaceResponseDto> places) {
                calls++;
                assertTrue(original.sameRequest(input));
                assertEquals(original.places(), places);
                if (next == null) throw new GenerationFailure("Gemini 호출에 실패했어요. HTTP 503");
                return new ItineraryRules(input.getStartDate(), input.getDays()).validate(next);
            }
        };

        // 일정 재생성 중 검색이나 추천이 다시 실행되면 테스트가 실패한다.
        var search = new PlaceService() {
            @Override
            public List<PlaceResponseDto> searchByTravelRequest(TravelRequestDto input, double lat, double lon) {
                return fail("장소 검색을 다시 호출했어요.");
            }
        };
        var recommendations = new GeminiPlaceService() {
            @Override
            public List<PlaceResponseDto> recommendPlaces(TravelRequestDto input, List<PlaceResponseDto> places) {
                return fail("장소 추천을 다시 호출했어요.");
            }
        };
        planner = new TripPlanner(ai, search, recommendations);
    }

    @Test
    void retryUsesOriginalPlaces() {
        TripPlan result = planner.schedule(original);
        assertEquals(1, calls);
        assertEquals(original.places(), result.places());
        assertEquals(List.of(evening), result.items());
        assertNull(result.scheduleError());
    }

    @Test
    void duplicatePlaceKeepsPreviousSchedule() {
        next = List.of(morning, evening);
        TripPlan result = planner.schedule(original);
        assertEquals(1, calls);
        assertEquals(original.items(), result.items());
        assertEquals(original.places(), result.places());
        assertNotNull(result.scheduleError());
    }

    @Test
    void serviceUnavailableKeepsPreviousSchedule() {
        next = null;
        TripPlan result = planner.schedule(original);
        assertEquals(1, calls);
        assertEquals(original.items(), result.items());
        assertEquals(original.places(), result.places());
        assertNotNull(result.scheduleError());
    }

    @Test
    void sameTicketCannotGenerateTwice() {
        var session = new PlanSession();
        assertEquals(PlanSession.Status.OK,
                session.update(session.view().ticket(), false, old -> original));
        String ticket = session.view().ticket();
        assertEquals(PlanSession.Status.OK, session.update(ticket, true, planner::schedule));
        assertEquals(PlanSession.Status.EXPIRED, session.update(ticket, true, planner::schedule));
        assertEquals(1, calls);
        assertEquals(List.of(evening), session.view().plan().items());
    }
}
