package com.example.vote.dto;

import lombok.*;

@Getter
@Setter
@Builder
@ToString
@AllArgsConstructor
@NoArgsConstructor
public class VoteCountDTO {
    private String optionText;
    private int voteCount;
}
