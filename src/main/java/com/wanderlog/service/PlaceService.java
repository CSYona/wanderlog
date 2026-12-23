package com.wanderlog.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.wanderlog.dto.PlaceResponseDto;
import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.util.StyleCategoryMapper;

import tools.jackson.databind.JsonNode;

@Service
public class PlaceService {

    @Value("${geoapify.api.key}")
    private String apiKey;

    @Value("${geoapify.places.url}")
    private String apiUrl;

    private final RestClient restClient = RestClient.create();

    public List<PlaceResponseDto> searchPlaces(
            double lat, double lon, String category) {

        return searchPlaces(lat, lon, category, 20);
    }

    public List<PlaceResponseDto> searchPlaces( // (오버로딩) 검색 결과 수를 직접 지정 
            double lat, double lon, String category, int limit) {

        // API 요청 URL 생성
        String url = UriComponentsBuilder
                .fromUriString(apiUrl)
                .queryParam("categories", category)
                .queryParam("filter",
                        "circle:" + lon + "," + lat + ",5000")
                .queryParam("limit", limit)
                .queryParam("apiKey", apiKey)
                .toUriString();

        // Geoapify API 호출
        JsonNode response = restClient.get()
                .uri(url)
                .retrieve()
                .body(JsonNode.class);

        List<PlaceResponseDto> places = new ArrayList<>();

        if (response == null) {
            return places;
        }

        // JSON 데이터 추출
        for (JsonNode feature : response.path("features")) {

            JsonNode properties = feature.path("properties");

            PlaceResponseDto dto = new PlaceResponseDto();

            dto.setPlaceId(properties.path("place_id").asString(""));
            dto.setName(properties.path("name").asString(""));
            dto.setAddress(properties.path("formatted").asString(""));

            dto.setLatitude(properties.path("lat").asDouble());
            dto.setLongitude(properties.path("lon").asDouble());

            List<String> categories = new ArrayList<>();

            for (JsonNode node : properties.path("categories")) {
                categories.add(node.asString(""));
            }

            dto.setCategories(categories);

            places.add(dto);
        }

        return places;
    }
    
    // 여행 조건을 기반으로 관광지 검색
    public List<PlaceResponseDto> searchByTravelRequest(
            TravelRequestDto request, double lat, double lon) {

        Map<String, PlaceResponseDto> uniquePlaces =
                new LinkedHashMap<>();

        for (String style : request.getStyles()) {

            String category =
                    StyleCategoryMapper.convert(List.of(style));

            List<PlaceResponseDto> places =
                    searchPlaces(lat, lon, category, 10);

            for (PlaceResponseDto place : places) {

                // 동일한 장소가 없으면 새로 저장
                PlaceResponseDto savedPlace =
                        uniquePlaces.computeIfAbsent(
                                place.getPlaceId(),
                                key -> place);

                // 해당 장소의 여행 스타일 추가
                if (!savedPlace.getMatchedStyles().contains(style)) {
                    savedPlace.getMatchedStyles().add(style);
                }
            }
        }

        return new ArrayList<>(uniquePlaces.values());
    }
}