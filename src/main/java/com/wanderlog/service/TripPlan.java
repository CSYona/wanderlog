package com.wanderlog.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.wanderlog.dto.PlaceResponseDto;
import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.ItineraryRules.Item;

// 사용자가 실제로 제출한 조건과 양쪽 결과를 함께 보관한다.
// 추천만 교체한 경우, 기존 일정이 어떤 목록을 바탕으로 만들어졌는지도 구분한다.
public record TripPlan(TravelRequestDto request, List<PlaceResponseDto> places,
                       List<Item> items, boolean grounded, boolean placesChanged,
                       String placeError, String scheduleError) {

    public record Day(int number, String date, List<Item> visits) {}

    public List<Day> days() {
        if (items.isEmpty()) return List.of();
        var dates = new ItineraryRules(request.getStartDate(), request.getDays()).dates();
        return dates.stream().map(date -> new Day(dates.indexOf(date) + 1, date,
                items.stream().filter(item -> date.equals(item.date())).toList())).toList();
    }

    public LocalDate endDate() {
        return request.getStartDate().plusDays(request.getDays() - 1L);
    }

    public boolean sameRequest(TravelRequestDto other) {
        return request.getDestination().equals(other.getDestination())
                && request.getStartDate().equals(other.getStartDate())
                && request.getDays().equals(other.getDays())
                && request.getPeople().equals(other.getPeople())
                && Objects.equals(request.getBudgetJpy(), other.getBudgetJpy())
                && request.getStyles().stream().sorted().toList()
                    .equals(other.getStyles().stream().sorted().toList());
    }

    // 저장본에는 일시적인 통신 오류 문구를 남기지 않는다.
    public TripPlan withoutErrors() {
        return new TripPlan(request, places, items, grounded, placesChanged, null, null);
    }
}
