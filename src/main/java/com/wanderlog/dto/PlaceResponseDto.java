package com.wanderlog.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PlaceResponseDto {

    private String placeId; // 장소 고유 ID
    private String name; // 장소명 
    private String address; // 주소
    private Double latitude; // 위도
    private Double longitude; // 경도
    private List<String> categories; // 장소 카테고리 
    
    // 해당 장소가 검색된 여행 스타일
    private List<String> matchedStyles = new ArrayList<>();
    
    // AI 추천 이유
    private String reason;

    // AI가 최종 선정한 여행 스타일
    private String recommendedStyle;
    
    // JSON 저장 형태 : 도쿄 타워가 사진 촬영과 야경에서 모두 검색된다면 다음과 같이 저장
//    {
//        "name": "Tokyo Tower",
//        "matchedStyles": ["photo", "nightview"]
//    }

}