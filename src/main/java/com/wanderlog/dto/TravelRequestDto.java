package com.wanderlog.dto;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public class TravelRequestDto {

    // 여행지 (도시 1개)
    @NotBlank(message = "여행지를 입력해주세요.")
    private String destination;

    // 출발일
    @NotNull(message = "출발일을 선택해주세요.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    // 여행 기간 (1~5일)
    @NotNull(message = "여행 기간을 입력해주세요.")
    @Min(value = 1, message = "여행 기간은 최소 1일입니다.")
    @Max(value = 5, message = "여행 기간은 최대 5일입니다.")
    private Integer days;

    // 여행 인원
    @NotNull(message = "여행 인원을 입력해주세요.")
    @Min(value = 1, message = "여행 인원은 최소 1명입니다.")
    private Integer people;

    // 여행 스타일 (복수 선택)
    @NotEmpty(message = "여행 스타일을 선택해주세요.")
    private List<@NotBlank String> styles;

    // 여행 예산 (엔화, 선택 입력)
    @Min(value = 0, message = "예산은 0엔 이상이어야 합니다.")
    private Integer budgetJpy;

    // 여행지 Getter, Setter
    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    // 출발일 Getter, Setter
    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    // 여행 기간 Getter, Setter
    public Integer getDays() {
        return days;
    }

    public void setDays(Integer days) {
        this.days = days;
    }

    // 여행 인원 Getter, Setter
    public Integer getPeople() {
        return people;
    }

    public void setPeople(Integer people) {
        this.people = people;
    }

    // 여행 스타일 Getter, Setter
    public List<String> getStyles() {
        return styles;
    }

    public void setStyles(List<String> styles) {
        this.styles = styles;
    }

    // 여행 예산 Getter, Setter
    public Integer getBudgetJpy() {
        return budgetJpy;
    }

    public void setBudgetJpy(Integer budgetJpy) {
        this.budgetJpy = budgetJpy;
    }
}