package com.example.vote.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@ToString
@AllArgsConstructor
@NoArgsConstructor
@EntityListeners(AuditingEntityListener.class)
@Entity(name="vote")
public class Vote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vote_id")
    private Long id;

    @Column(name = "kakao_id")
    private Long kakaoId;

    @Column(name = "vote_password")
    private String votePassword;

    @ManyToOne
    @JoinColumn(name = "meet_id")
    private Meet meet;

    @Enumerated(EnumType.STRING)
    @Column(name = "vote_type")
    private VoteType voteType;

    @Column(name = "allow_multiple_votes")
    private Boolean allowMultipleVotes = false;

    @Column(name = "max_options")
    private Integer maxOptions;

    @Column(name = "upd_yn")
    private String updYn = "N";

    @Column(name = "del_yn")
    private String delYn = "N";

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @JoinColumn(name = "title")
    private String title;

    @Transient
    @Column(name = "formatted_created_date")
    private String formattedCreatedDate;

    @CreatedDate
    @Column(name = "created_date", updatable = false)
    private LocalDateTime createdDate;

    @LastModifiedDate
    @Column(name = "updated_date")
    private LocalDateTime updatedDate;

    public enum VoteType {
        PUBLIC,
        PRIVATE
    }

    public String getFormattedCreatedDate() {
        return formattedCreatedDate;
    }

    public void setFormattedCreatedDate(String formattedCreatedDate) {
        this.formattedCreatedDate = formattedCreatedDate;
    }

}
