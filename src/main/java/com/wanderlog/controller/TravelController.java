package com.wanderlog.controller;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.wanderlog.dto.PlaceResponseDto;
import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.GeminiPlaceService;
import com.wanderlog.service.ItineraryService;
import com.wanderlog.service.PlaceService;

@Controller
public class TravelController {

	private final ItineraryService itineraryService;
	private final PlaceService placeService;
	private final GeminiPlaceService geminiPlaceService;

	public TravelController(
	        ItineraryService itineraryService,
	        PlaceService placeService,
	        GeminiPlaceService geminiPlaceService) {

	    this.itineraryService = itineraryService;
	    this.placeService = placeService;
	    this.geminiPlaceService = geminiPlaceService;
	}
	
	private record Coordinates(double lat, double lon) {}

	private static final Map<String, Coordinates> CITY_COORDINATES =
	        Map.of(
	            "Tokyo", new Coordinates(35.6812, 139.7671),
	            "Osaka", new Coordinates(34.6937, 135.5023),
	            "Kyoto", new Coordinates(35.0116, 135.7681),
	            "Fukuoka", new Coordinates(33.5902, 130.4017),
	            "Sapporo", new Coordinates(43.0618, 141.3545),
	            "Nagoya", new Coordinates(35.1815, 136.9066),
	            "Kobe", new Coordinates(34.6901, 135.1956),
	            "Yokohama", new Coordinates(35.4437, 139.6380),
	            "Kamakura", new Coordinates(35.3192, 139.5467),
	            "Naha", new Coordinates(26.2124, 127.6809)
	        );

    // 여행 입력 화면 표시
    @GetMapping("/")
    public String index(Model model) {

        model.addAttribute("travelRequestDto",
                new TravelRequestDto());

        return "index";
    }

    // 여행 일정 생성 요청
    @PostMapping("/travel")
    public String createTravel(
            @Valid @ModelAttribute("travelRequestDto")
            TravelRequestDto travelRequestDto,
            BindingResult bindingResult,
            Model model) {

        // 1. 사용자 입력값 검사
        if (bindingResult.hasErrors()) {
            return "index";
        }

        // 2. 선택한 도시의 좌표 조회
        Coordinates coordinates = CITY_COORDINATES.get(
                travelRequestDto.getDestination());

        if (coordinates == null) {
            bindingResult.rejectValue(
                    "destination",
                    "invalid.destination",
                    "지원하지 않는 여행지입니다.");

            return "index";
        }
        
        // 선택한 도시의 위도와 경도를 index.html에 전달
        model.addAttribute("lat", coordinates.lat());
        model.addAttribute("lon", coordinates.lon());

        List<PlaceResponseDto> recommendations = List.of();

        // 3. 실제 장소 검색 및 AI 추천 (B)
        try {

            List<PlaceResponseDto> candidates =
                    placeService.searchByTravelRequest(
                            travelRequestDto,
                            coordinates.lat(),
                            coordinates.lon());

            recommendations =
                    geminiPlaceService.recommendPlaces(
                            travelRequestDto,
                            candidates);

            if (recommendations.isEmpty()) {
                model.addAttribute("recommendationError",
                        "추천할 수 있는 장소가 없습니다.");
            }

        } catch (RuntimeException e) {

            model.addAttribute("recommendationError",
                    "장소 추천에 실패했습니다. 다시 시도해 주세요.");

            System.err.println("장소 추천 오류: "
                    + e.getClass().getSimpleName());
        }

        // 추천 장소 및 이유를 화면에 전달
        model.addAttribute("recommendations", recommendations);

        // 4. 여행 일정 생성 (A)
        try {

            List<com.wanderlog.service.ItineraryRules.Item> items;

            if (recommendations.isEmpty()) {

                // 추천 실패 시 기존 방식으로 일정 생성
                items = itineraryService.generate(
                        travelRequestDto);

            } else {

                // 추천 장소 기반 일정 생성
                items = itineraryService.generate(
                        travelRequestDto,
                        recommendations);
            }

            // 5. 여행 일정 화면에 전달
            model.addAttribute("itinerary", items);

        } catch (IllegalArgumentException e) {

            model.addAttribute("itineraryError",
                    e.getMessage() + " 다시 생성해 주세요.");

        } catch (IllegalStateException e) {

            model.addAttribute("itineraryError",
                    e.getMessage());
        }

        return "index";
    }
}