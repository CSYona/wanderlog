package com.wanderlog.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.wanderlog.dto.TravelRequestDto;

@Controller
public class TravelController {

    @GetMapping("/")
    public String index(Model model) {

        model.addAttribute("travelRequestDto",
                new TravelRequestDto());

        return "index";
    }
}