package com.wanderlog.dto;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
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

    // 여행 예산 (엔화)
    @Min(value = 0, message = "예산은 0엔 이상이어야 합니다.")
    private Integer budgetJpy;

}