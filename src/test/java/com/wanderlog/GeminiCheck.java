package com.wanderlog;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

// src/test/java/com/wanderlog/GeminiCheck.java
// STS에서 Java Application으로 직접 실행할 때만 요청을 한 번 보냅니다.
public class GeminiCheck {
    private static final String MODEL = "gemini-3.1-flash-lite";
    private static final URI ENDPOINT = URI.create(
            "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent");

    public static void main(String[] args) {
        // 1. STS 실행 설정에서 키를 읽습니다. 키는 코드나 콘솔에 쓰지 않습니다.
        String key = System.getenv("GEMINI_API_KEY");
        if (key == null || key.isBlank()) {
            System.out.println("GeminiCheck의 Environment에 GEMINI_API_KEY를 등록한 뒤 다시 실행하세요.");
            return;
        }

        // 2. 기본값은 A의 일정 예시입니다. B는 프로그램 인수에 places 를 입력합니다.
        // 고정 예제 전용입니다. 실제 사용자 입력은 JSON 직렬화 도구로 변환하세요.
        String prompt = args.length > 0 && "places".equalsIgnoreCase(args[0])
                ? "예시 후보 P1 도쿄역 상점가, P2 우에노 공원 중 쇼핑에 맞는 한 곳을 골라 ID와 이유를 한국어로 한 줄만 적어줘."
                : "도쿄 1일 여행, 2명, 맛집과 쇼핑을 좋아해. 오전과 오후 일정 한 개씩을 한국어 두 줄로 제안해줘.";
        String body = """
                {
                  "contents": [{"role":"user","parts":[{"text":"%s"}]}]
                }
                """.formatted(prompt);

        // 3. API 키는 요청 헤더에 넣고, 여행 조건은 본문에 담습니다.
        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).build()) {
            HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("x-goog-api-key", key.strip())
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            // 4. 통신 성공과 실제 답변 생성을 구분하기 위해 응답 원문을 확인합니다.
            System.out.println("HTTP " + response.statusCode());
            switch (response.statusCode()) {
                case 200 -> {
                    System.out.println("아래 JSON에서 candidates 안의 content, parts, text를 확인하세요.");
                    System.out.println(response.body().replace(key.strip(), "[키 숨김]"));
                }
                case 400, 401, 403 -> System.out.println("키 값, 사용 권한, 프로젝트 인증 및 요청 형식을 확인하세요.");
                case 404 -> System.out.println("AI Studio에서 모델 이름과 사용 가능 여부를 확인하세요.");
                case 429 -> System.out.println("AI Studio에서 분당 및 일일 사용 한도를 확인하세요.");
                default -> System.out.println("응답 상태를 확인하세요. 서버 오류라면 잠시 후 다시 시도하세요.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("요청이 중단되었습니다.");
        } catch (IOException e) {
            System.out.println("연결을 확인하세요. 오류 유형: " + e.getClass().getSimpleName());
        } catch (IllegalArgumentException e) {
            System.out.println("API 키에 줄바꿈이나 잘못된 문자가 있는지 확인하세요.");
        }
    }
}
