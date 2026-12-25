package com.wanderlog.controller;

import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.wanderlog.dto.TravelRequestDto;
import com.wanderlog.service.TripPlan;
import com.wanderlog.service.TripPlanner;

@Controller
public class TravelController {
    private static final Map<String, String> STYLES = Map.of(
            "food", "맛집", "shopping", "쇼핑", "nature", "자연·힐링", "culture", "역사·문화",
            "activity", "액티비티", "anime", "애니메이션", "photo", "사진 촬영", "nightview", "야경");

    private final TripPlanner planner;
    private final PlanSession session;

    public TravelController(TripPlanner planner, PlanSession session) {
        this.planner = planner;
        this.session = session;
    }

    @ModelAttribute
    public void preventCaching(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
    }

    @GetMapping("/")
    public String index(Model model) {
        TravelRequestDto empty = new TravelRequestDto();
        empty.setDays(3);
        empty.setPeople(2);
        model.addAttribute("travelRequestDto", empty);
        model.addAttribute("ticket", session.view().ticket());
        return "index";
    }

    // POST 이후 GET을 사용해 새로고침할 때 외부 API를 다시 호출하지 않는다.
    @GetMapping("/travel")
    public String show(Model model) {
        var view = session.view();
        TripPlan plan = view.plan();
        if (plan == null) return index(model);
        model.addAttribute("ticket", view.ticket());
        model.addAttribute("travelRequestDto", plan.request());
        model.addAttribute("plan", plan);
        model.addAttribute("scheduleMessage", scheduleMessage(plan));
        model.addAttribute("city", planner.cityName(plan.request().getDestination()));
        model.addAttribute("styleNames", STYLES);
        model.addAttribute("days", plan.days());
        return "index";
    }

    @PostMapping("/travel")
    public String createTravel(@Valid @ModelAttribute("travelRequestDto") TravelRequestDto request,
            BindingResult errors, @RequestParam(name = "ticket", required = false) String ticket,
            Model model, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                planner.validate(request);
            } catch (IllegalArgumentException ex) {
                errors.reject("invalid.request", ex.getMessage());
            }
        }
        if (errors.hasErrors()) {
            model.addAttribute("ticket", session.view().ticket());
            return "index";
        }
        return finish(session.update(ticket, false, old -> planner.create(request, old)), flash);
    }

    // 세션에 저장된 여행 조건과 추천 장소로 일정만 다시 생성한다.
    @PostMapping("/travel/itinerary")
    public String retryItinerary(@RequestParam(name = "ticket", required = false) String ticket, RedirectAttributes flash) {
        flash.addFlashAttribute("focusPanel", "schedule");
        return finish(session.update(ticket, true, planner::schedule), flash);
    }

    // 화면과 서버가 같은 추천 목록을 사용하도록 재추천도 세션에 반영한다.
    @PostMapping("/travel/places")
    public String retryPlaces(@RequestParam(name = "ticket", required = false) String ticket, RedirectAttributes flash) {
        flash.addFlashAttribute("focusPanel", "spots");
        return finish(session.update(ticket, true, planner::recommend), flash);
    }

    private String scheduleMessage(TripPlan plan) {
        String error = plan.scheduleError();
        if (error != null && error.contains("HTTP 503")) {
            return "일정 생성 서비스가 일시적으로 응답하지 않아요. 잠시 후 다시 시도해 주세요."
                    + (plan.items().isEmpty() ? "" : " 이전 일정을 유지했어요.");
        }
        return error;
    }

    private String finish(PlanSession.Status status, RedirectAttributes flash) {
        if (status == PlanSession.Status.BUSY) {
            flash.addFlashAttribute("notice", "먼저 요청한 작업이 진행 중이에요. 잠시 후 새로고침해 주세요.");
        } else if (status == PlanSession.Status.EXPIRED) {
            flash.addFlashAttribute("notice", "화면이 바뀌었거나 세션이 만료되어 요청을 보내지 않았어요. 조건을 확인해 주세요.");
        }
        return "redirect:/travel";
    }
}
