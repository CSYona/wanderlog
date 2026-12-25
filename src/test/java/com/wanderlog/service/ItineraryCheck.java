package com.wanderlog.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.wanderlog.service.ItineraryRules;
import com.wanderlog.service.ItineraryRules.Item;

// STS에서 Run As → Java Application. 외부 API와 키 없이 실행한다.
public class ItineraryCheck {
    private static int passed;
    private static final String D1 = "2026-12-31", D2 = "2027-01-01", D3 = "2027-01-02";

    private static Item visit(String date, String time) {
        return new Item(date, time, "도쿄역", "역 주변 산책");
    }

    public static void main(String[] args) {
        LocalDate start = LocalDate.parse(D1);
        ItineraryRules rules = new ItineraryRules(start, 3);
        String prompt = rules.buildPrompt("도쿄", 2, List.of("맛집", "쇼핑"), null);
        System.out.println(prompt);
        check("출발일부터 3일", rules.dates().equals(List.of(D1, D2, D3))
                && prompt.contains(D1 + ", " + D2 + ", " + D3));
        check("선택 예산 미입력", prompt.contains("미지정"));
        check("0엔과 미입력 구별", rules.buildPrompt("교토", 1, List.of("쇼핑"), 0).contains("총예산 0엔"));
        Item a = visit(D1, "00:00"), b = visit(D2, "10:00"), c = visit(D3, "23:59");
        Item evening = visit(D2, "19:30");
        check("같은 날 복수 일정 및 정렬", rules.validate(List.of(c, evening, b, a))
                .equals(List.of(a, b, evening, c)));
        check("당일치기", new ItineraryRules(start, 1).validate(List.of(a)).size() == 1);
        ItineraryRules five = new ItineraryRules(LocalDate.of(2028, 2, 27), 5);
        check("윤년 5일", five.dates().contains("2028-02-29")
                && five.validate(five.dates().stream().map(d -> visit(d, "09:00")).toList()).size() == 5);
        reject("0일", () -> new ItineraryRules(start, 0));
        reject("6일", () -> new ItineraryRules(start, 6));
        reject("출발일 전", () -> rules.validate(List.of(a,b,c,visit("2026-12-30", "12:00"))));
        reject("종료일 후", () -> rules.validate(List.of(a,b,c,visit("2027-01-03", "12:00"))));
        reject("중간 날짜 누락", () -> rules.validate(List.of(a, c)));
        // 같은 날짜, 같은 시간은 거절
        reject("같은 날 같은 시각", () -> rules.validate(List.of(
             a, b, c,
             new Item(D2, "10:00", "도쿄 타워", "전망대 관람")
             )));
        // 다른 날짜, 같은 시간은 허용
        check("다른 날 같은 시각 허용",
             rules.validate(List.of(
                     visit(D1, "10:00"), b, c
             )).size() == 3);
        reject("첫날 누락", () -> rules.validate(List.of(b,c)));
        reject("마지막 날 누락", () -> rules.validate(List.of(a,b)));
        reject("날짜 없음", () -> rules.validate(List.of(a,visit(null,"09:00"),c)));
        reject("잘못된 날짜", () -> rules.validate(List.of(a,b,c,visit("2027-02-30","09:00"))));
        for (String t : Arrays.asList(null, "", "  ", "9:00", "24:00", "12:60", "오후", "10:30:00")) {
            reject("시간 오류 [" + t + "]", () -> rules.validate(List.of(a,b,c,visit(D2,t))));
        }
        reject("장소 누락", () -> rules.validate(List.of(a,b,new Item(D3,"12:00"," ","산책"))));
        reject("활동 누락", () -> rules.validate(List.of(a,b,new Item(D3,"12:00","역",null))));
        reject("빈 목록", () -> rules.validate(List.of()));
        reject("목록 누락", () -> rules.validate(null));
        List<Item> withNull = new ArrayList<>(List.of(a,b,c));
        withNull.add(null);
        reject("빈 행", () -> rules.validate(withNull));
     // 장소 ID가 포함된 일정 생성
        Item first = new Item(
                D1, "09:00", "도쿄역", "산책", "P1");

        // 같은 날 동일 장소 방문 거절
        reject("같은 날 동일 장소 중복", () ->
                rules.validate(List.of(
                        first,
                        new Item(D1, "15:00",
                                "도쿄역", "쇼핑", "P1"),
                        b, c
                )));

        // 다른 날 동일 장소 방문 허용
        check("다른 날 동일 장소 허용",
                rules.validate(List.of(
                        first,
                        new Item(D2, "15:00",
                                "도쿄역", "쇼핑", "P1"),
                        c
                )).size() == 3);
        System.out.println("PASS " + passed + "건");
    }

    private static void reject(String name, Runnable test) {
        try {
            test.run();
        } catch (IllegalArgumentException expected) {
            System.out.println("통과 - " + name + " / " + expected.getMessage());
            passed++;
            return;
        }
        throw new AssertionError(name + " 거절 실패");
    }

    private static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError(name);
        System.out.println("통과 - " + name);
        passed++;
    }
}
