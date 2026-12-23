package com.wanderlog.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.wanderlog.dto.PlaceResponseDto;
import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.GeminiPlaceService;
import com.wanderlog.service.PlaceService;

@RestController
@RequestMapping("/api/places")
public class PlaceController {

	private final PlaceService placeService;
	private final GeminiPlaceService geminiPlaceService;

	public PlaceController(
	        PlaceService placeService,
	        GeminiPlaceService geminiPlaceService) {

	    this.placeService = placeService;
	    this.geminiPlaceService = geminiPlaceService;
	}

    // 기존 GET 방식 검색
    @GetMapping
    public List<PlaceResponseDto> searchPlaces(
            @RequestParam("lat") double lat,
            @RequestParam("lon") double lon,
            @RequestParam("category") String category) {

        return placeService.searchPlaces(lat, lon, category);
    }

    // 여행 조건 기반 관광지 검색
    @PostMapping("/recommend")
    public List<PlaceResponseDto> recommendPlaces(
            @Valid @RequestBody TravelRequestDto request,
            @RequestParam("lat") double lat,
            @RequestParam("lon") double lon) {

        try {
            return placeService.searchByTravelRequest(
                    request, lat, lon);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }
    
    // AI 추천 API 메서드 
    @PostMapping("/ai-recommend")
    public List<PlaceResponseDto> aiRecommend(
            @Valid @RequestBody TravelRequestDto request,
            @RequestParam("lat") double lat,
            @RequestParam("lon") double lon) {

        // 1. Geoapify에서 실제 장소 검색
        List<PlaceResponseDto> candidates =
                placeService.searchByTravelRequest(
                        request, lat, lon);

        // 2. Gemini 추천 및 필터링
        return geminiPlaceService.recommendPlaces(
                request, candidates);
    }
    
}