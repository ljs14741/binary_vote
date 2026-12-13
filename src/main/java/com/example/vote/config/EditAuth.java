package com.example.vote.config;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

// 수정·삭제 전 비밀번호 확인 표시를 세션에 남기고 검사함
public final class EditAuth {

    // 확인 표시 유효시간 10분
    public static final long TTL_MILLIS = 10 * 60 * 1000L;

    private EditAuth() {
    }

    public static String voteKey(Long voteId) {
        return "voteAuth:" + voteId;
    }

    public static String meetKey(Long meetId) {
        return "meetAdmin:" + meetId;
    }

    // 비밀번호 맞으면 확인 시각 저장
    public static void mark(HttpSession session, String key) {
        session.setAttribute(key, System.currentTimeMillis());
    }

    public static boolean isValid(HttpSession session, String key) {
        Object value = session.getAttribute(key);
        if (!(value instanceof Long checkedAt)) {
            return false;
        }
        if (System.currentTimeMillis() - checkedAt > TTL_MILLIS) {
            session.removeAttribute(key);
            return false;
        }
        return true;
    }

    // 확인 표시 없으면 403
    public static void require(HttpSession session, String key) {
        if (!isValid(session, key)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "비밀번호 확인이 필요합니다.");
        }
    }

    public static void clear(HttpSession session, String key) {
        session.removeAttribute(key);
    }
}
