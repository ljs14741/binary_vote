package com.example.vote.service;

// 투표를 받을 수 없을 때 던짐. code 는 주소 ?error= 로 넘기고 문구는 vote.html 이 정함
public class VoteRejectedException extends IllegalArgumentException {

    public static final String ALREADY_VOTED = "already-voted";
    public static final String MULTIPLE_NOT_ALLOWED = "multiple-not-allowed";

    private final String code;

    public VoteRejectedException(String code) {
        super(code);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
