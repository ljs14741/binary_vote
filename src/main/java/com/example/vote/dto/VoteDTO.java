package com.example.vote.dto;

import com.example.vote.entity.Meet;
import com.example.vote.entity.Vote;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class VoteDTO {

    private Long id;
    private Long meetId;
    private Long kakaoId;
    private String votePassword;
    private Vote.VoteType voteType;
    private Boolean allowMultipleVotes;
    private Integer maxOptions;
    private LocalDateTime endTime;
    private String title;
    private String formattedCreatedDate;
    private String updYn;
    private String delYn;
    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;
}