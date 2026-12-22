package com.wanderlog.dto;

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

}