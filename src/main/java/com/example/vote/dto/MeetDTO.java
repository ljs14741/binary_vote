package com.example.vote.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MeetDTO {
    private Long id;
    private String meetName;
    private String createdPassword;
    private String meetPassword;
    private LocalDateTime endDateTime;
    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;
}
