package com.wanderlog.util;

import java.util.List;
import java.util.Locale;
import java.util.Map;

// 여행 스타일을 Geoapify 카테고리로 변환하는 전용 클래스

public class StyleCategoryMapper {
	
	// 여행 스타일과 카테고리의 대응 관계 저장
	private static final Map<String, String> CATEGORY_MAP = Map.of(

		    // 맛집
		    "food", "catering.restaurant,catering.cafe",

		    // 쇼핑
		    "shopping", "commercial.shopping_mall,"
		              + "commercial.department_store,"
		              + "commercial.gift_and_souvenir",

		    // 자연·힐링
		    "nature", "leisure.park,leisure.spa,"
		            + "natural.mountain,natural.water.hot_spring",

		    // 역사·문화
		    "culture", "heritage,entertainment.museum,"
		             + "tourism.sights.castle,"
		             + "tourism.sights.place_of_worship,"
		             + "entertainment.culture.gallery",

		    // 액티비티
		    "activity", "entertainment.theme_park,"
		              + "entertainment.activity_park,"
		              + "entertainment.aquarium,"
		              + "entertainment.zoo,"
		              + "entertainment.escape_game",

		    // 애니메이션
		    "anime", "commercial.hobby.anime,"
		           + "commercial.hobby.collecting,"
		           + "commercial.toy_and_game",

		    // 사진 촬영
		    "photo", "tourism.attraction.viewpoint,"
		           + "tourism.attraction.artwork,"
		           + "tourism.sights,leisure.park.garden",

		    // 야경
		    "nightview", "tourism.attraction.viewpoint,"
		               + "tourism.sights.tower,"
		               + "tourism.sights.bridge"
		);
	
	// 지원하는 여행 스타일인지 확인
	public static boolean supports(String style) {
	    return style != null
	            && CATEGORY_MAP.containsKey(
	                    style.trim().toLowerCase(Locale.ROOT));
	}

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