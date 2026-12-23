package com.wanderlog.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.wanderlog.dto.TravelRequestDto;

import jakarta.validation.Valid;

@Controller
public class TravelController {

    @GetMapping("/")
    public String index(Model model) {

        model.addAttribute("travelRequestDto",
                new TravelRequestDto());

        return "index";
    }
    @PostMapping("/travel")
    public String createTravel(
            @Valid @ModelAttribute("travelRequestDto")
            TravelRequestDto travelRequestDto,
            BindingResult bindingResult) {

    	// 입력값 유효성 검사
    	if (bindingResult.hasErrors()) {

    	    System.out.println("===== 입력 오류 발생 =====");

    	    bindingResult.getFieldErrors().forEach(error -> {
    	        System.out.println(
    	            error.getField() + " : " + error.getDefaultMessage()
    	        );
    	    });

    	    return "index";
    	}
        // 입력 데이터 확인용 출력
        System.out.println("===== 여행 정보 확인 =====");
        System.out.println("여행지 : " + travelRequestDto.getDestination());
        System.out.println("출발일 : " + travelRequestDto.getStartDate());
        System.out.println("여행 기간 : " + travelRequestDto.getDays());
        System.out.println("여행 인원 : " + travelRequestDto.getPeople());
        System.out.println("여행 스타일 : " + travelRequestDto.getStyles());
        System.out.println("여행 예산 : " + travelRequestDto.getBudgetJpy());

        return "index";
    }
}