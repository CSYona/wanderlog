package com.wanderlog.util;

import java.util.List;
import java.util.Locale;
import java.util.Map;

// 여행 스타일을 Geoapify 카테고리로 변환하는 전용 클래스

public class StyleCategoryMapper {

    private static final Map<String, String> CATEGORY_MAP = Map.of( // 여행 스타일과 카테고리의 대응 관계 저장 
        "tourism", "tourism.sights",
        "cafe", "catering.cafe",
        "food", "catering.restaurant",
        "shopping", "commercial.shopping_mall",
        "nature", "leisure.park",
        "museum", "entertainment.museum",
        "culture", "heritage"
    );

    public static String convert(List<String> styles) {

        return styles.stream() // stream() : 리스트 데이터 순차적으로 처리 
                .map(style -> style.trim().toLowerCase(Locale.ROOT)) // map() : 여행 스타일을 카테고리로 변환 
                .map(style -> {
                    String category = CATEGORY_MAP.get(style);

                    if (category == null) {
                        throw new IllegalArgumentException(
                                "지원하지 않는 여행 스타일: " + style);
                    }

                    return category;
                })
                .distinct() // 중복 제거 
                .collect(java.util.stream.Collectors.joining(","));
    }
}