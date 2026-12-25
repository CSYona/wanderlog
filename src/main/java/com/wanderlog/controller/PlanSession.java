package com.wanderlog.controller;

import java.util.UUID;
import java.util.function.UnaryOperator;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import com.wanderlog.service.TripPlan;

// 브라우저 세션마다 마지막 결과 한 건과 한 번만 쓸 수 있는 요청 번호를 유지한다.
@Component
@SessionScope
public class PlanSession {
    public record View(String ticket, TripPlan plan) {}
    public enum Status { OK, BUSY, EXPIRED }
    private View current = new View(UUID.randomUUID().toString(), null);
    private boolean busy;

    public synchronized View view() {
        return current;
    }

    public Status update(String ticket, boolean needsPlan, UnaryOperator<TripPlan> operation) {
        TripPlan previous;
        synchronized (this) {
            if (busy) return Status.BUSY;
            if (!current.ticket().equals(ticket) || (needsPlan && current.plan() == null)) {
                return Status.EXPIRED;
            }
            busy = true;
            previous = current.plan();
        }
        try {
            // 외부 요청이 진행되는 동안 두 번째 요청은 대기하지 않고 바로 종료한다.
            TripPlan next = operation.apply(previous);
            synchronized (this) {
                current = new View(UUID.randomUUID().toString(), next);
            }
            return Status.OK;
        } finally {
            synchronized (this) {
                busy = false;
            }
        }
    }
}
