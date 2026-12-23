package com.wanderlog.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.ItineraryService;

import jakarta.validation.Valid;

@Controller
public class TravelController {

    private final ItineraryService itineraryService;

    // 생성자를 통한 서비스 주입
    public TravelController(ItineraryService itineraryService) {
        this.itineraryService = itineraryService;
    }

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

        try {

            // 2. Gemini API를 활용하여 여행 일정 생성
            var items = itineraryService.generate(travelRequestDto);

            // 3. 생성된 일정을 화면에 전달
            model.addAttribute("itinerary", items);

            // 4. 개발 중 콘솔 확인용
            System.out.println("===== AI 여행 일정 생성 완료 =====");

            items.forEach(item -> {
                System.out.println("날짜 : " + item.date());
                System.out.println("시간 : " + item.time());
                System.out.println("장소 : " + item.place());
                System.out.println("활동 : " + item.activity());
                System.out.println("--------------------");
            });

        } catch (IllegalArgumentException e) {

            // AI 응답 데이터 오류
            model.addAttribute("itineraryError",
                    e.getMessage() + " 다시 생성해 주세요.");

            System.out.println("일정 검증 오류 : " + e.getMessage());

        } catch (IllegalStateException e) {

            // API 호출 오류
            model.addAttribute("itineraryError", e.getMessage());

            System.out.println("API 호출 오류 : " + e.getMessage());
        }

        return "index";
    }
}