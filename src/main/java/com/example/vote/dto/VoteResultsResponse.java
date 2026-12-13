package com.example.vote.dto;

import com.example.vote.entity.Options;
import com.example.vote.entity.Vote;

import java.util.List;
import java.util.Map;

// 투표 결과 화면 데이터. options 는 표 많은 순, results 는 선택지 번호 → 표 수
public record VoteResultsResponse(
        Vote vote,
        List<Options> options,
        Map<Long, Long> results,
        Long totalParticipants,
        long totalVotes,
        Options winner,
        double winnerPercent,
        boolean winnerTied,
        List<String> colorPalette
) {}
