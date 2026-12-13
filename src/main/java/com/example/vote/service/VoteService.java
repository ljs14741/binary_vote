package com.example.vote.service;

import com.example.vote.dto.VoteDTO;
import com.example.vote.entity.Meet;
import com.example.vote.entity.Options;
import com.example.vote.entity.Vote;
import com.example.vote.entity.VoteResult;
import com.example.vote.repository.MeetRepository;
import com.example.vote.repository.VoteResultRepository;
import com.example.vote.repository.VoteRepository;
import com.example.vote.repository.OptionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class VoteService {
    @Autowired
    private VoteRepository voteRepository;

    @Autowired
    private OptionRepository optionRepository;

    @Autowired
    private VoteResultRepository voteResultRepository;

    @Autowired
    private MeetRepository meetRepository;

    private DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy년 M월 d일 a h시 m분");

    public Page<Vote> getPagedPublicVotes(int page, int size, String sort) {

        // 인기순: 투표 수로 정렬하는 커스텀 쿼리
        if ("popular".equals(sort)) {
            Pageable pageable = PageRequest.of(page, size);
            Page<Vote> votePage = voteRepository.findByVoteTypeOrderByPopularity(Vote.VoteType.PUBLIC, pageable);

            formatCreatedDate(votePage);
            return votePage;
        }

        // 최신순 (기본)
        else {
            Pageable pageable = PageRequest.of(page, size, Sort.by("createdDate").descending());
            Page<Vote> votePage = voteRepository.findByVoteType(Vote.VoteType.PUBLIC, pageable);

            formatCreatedDate(votePage);
            return votePage;
        }
    }

    private void formatCreatedDate(Page<Vote> votePage) {
        votePage.getContent().forEach(vote -> {
            if (vote.getCreatedDate() != null) {
                vote.setFormattedCreatedDate(vote.getCreatedDate().format(formatter));
            }
        });
    }

    @Transactional
    public Vote createVote(VoteDTO voteDTO, List<String> options) {
        Meet meet = null;
        if (voteDTO.getMeetId() != null) {
            meet = meetRepository.findById(voteDTO.getMeetId())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid meet ID: " + voteDTO.getMeetId()));
        }

        // 생성은 항상 새 id (폼의 id·날짜는 안 씀)
        Vote vote = Vote.builder()
                .kakaoId(voteDTO.getKakaoId())
                .votePassword(voteDTO.getVotePassword())
                .meet(meet)
                .voteType(voteDTO.getVoteType())
                .allowMultipleVotes(voteDTO.getAllowMultipleVotes())
                .maxOptions(voteDTO.getMaxOptions())
                .endTime(voteDTO.getEndTime())
                .title(voteDTO.getTitle())
                .updYn("N")
                .delYn("N")
                .build();

        Vote savedVote = voteRepository.save(vote);
        long optionNumber = 1;
        for (String optionText : options) {
            Options option = new Options();
            option.setOptionNumber(optionNumber);
            option.setVote(savedVote);
            option.setOptionText(optionText);
            optionRepository.save(option);
            optionNumber++;
        }
        return savedVote;
    }

    @Transactional
    public Vote updateVote(Long id, VoteDTO voteDTO, List<String> options) {
        // 기존 투표를 읽어 제목·중복투표 설정만 바꿈
        Vote vote = getVoteById(id);
        vote.setTitle(voteDTO.getTitle());
        vote.setAllowMultipleVotes(Boolean.TRUE.equals(voteDTO.getAllowMultipleVotes()));
        vote.setMaxOptions(voteDTO.getMaxOptions());
        vote.setUpdYn("Y");
        // 비밀번호 칸 비우면 기존 비밀번호 유지
        if (voteDTO.getVotePassword() != null && !voteDTO.getVotePassword().isBlank()) {
            vote.setVotePassword(voteDTO.getVotePassword());
        }
        Vote savedVote = voteRepository.save(vote);
        // 옛 선택지는 하나씩 지움 (한 번에 지우는 deleteByVoteId 는 동시 수정 때 문제가 있었음)
        List<Options> existingOptions = optionRepository.findByVoteId(savedVote.getId());
        for (Options option : existingOptions) {
            optionRepository.delete(option);
        }
        long optionNumber = 1;
        for (String optionText : options) {
            Options option = new Options();
            option.setOptionNumber(optionNumber);
            option.setVote(savedVote);
            option.setOptionText(optionText);
            optionRepository.save(option);
            optionNumber++;
        }
        return savedVote;
    }

    @Transactional
    public void deleteVote(Long id) {
        voteResultRepository.deleteByVoteId(id);

        List<Options> options = optionRepository.findByVoteId(id);
        for (Options option : options) {
            optionRepository.delete(option);
        }
        voteRepository.deleteById(id);
    }

    public List<Vote> getAllPublicVotes() {
        List<Vote> votes = voteRepository.findAllPublicVotesOrderByCreatedDateDesc();
        for (Vote vote : votes) {
            vote.setFormattedCreatedDate(vote.getCreatedDate().format(formatter));
        }
        return votes;
    }

    // 비공개 투표 조회 (선택한 모임)
    public List<Vote> getAllPrivateVotes(Long meetId) {
        List<Vote> votes = voteRepository.findPrivateVotesByMeetId(meetId);
        for (Vote vote : votes) {
            vote.setFormattedCreatedDate(vote.getCreatedDate().format(formatter));
        }
        return votes;
    }

    public Long getResultCountByVoteId(Long voteId) {
        return voteResultRepository.countByVoteId(voteId);
    }

    public Vote getVoteById(Long id) {
        return voteRepository.findById(id).orElseThrow(() -> new RuntimeException("Vote not found"));
    }

    public void vote(Long voteId, Long optionNumber, String sessionId) {
        // 중복 투표 확인
        List<VoteResult> existingVotes = voteResultRepository.findByVoteIdAndUserId(voteId, sessionId);
        if (!existingVotes.isEmpty()) {
            throw new IllegalArgumentException("You have already voted.");
        }

        Vote vote = getVoteById(voteId);
        Options option = optionRepository.findByVoteIdAndOptionNumber(voteId, optionNumber).orElseThrow(() -> new RuntimeException("Option not found"));

        VoteResult voteResult = new VoteResult();
        voteResult.setOptionNumber(optionNumber);
        voteResult.setVote(vote);
        voteResult.setUserId(sessionId);

        voteResultRepository.save(voteResult);
    }

    // 중복 투표 처리
    @Transactional
    public void voteMultiple(Long voteId, List<Long> optionNumbers, String sessionId) {
        List<VoteResult> existingVotes = voteResultRepository.findByVoteIdAndUserId(voteId, sessionId);
        if (!existingVotes.isEmpty()) {
            throw new IllegalArgumentException("You have already voted.");
        }

        Vote vote = getVoteById(voteId);

        for (Long optionNumber : optionNumbers) {
            Options option = optionRepository.findByVoteIdAndOptionNumber(voteId, optionNumber)
                    .orElseThrow(() -> new RuntimeException("Option not found"));

            VoteResult voteResult = new VoteResult();
            voteResult.setOptionNumber(optionNumber);
            voteResult.setVote(vote);
            voteResult.setUserId(sessionId);
            voteResultRepository.save(voteResult);
        }
    }

    public Long getUniqueUserCountByVoteId(Long voteId) {
        List<VoteResult> voteResults = voteResultRepository.findByVoteId(voteId);
        Set<String> uniqueUserIds = voteResults.stream()
                .map(VoteResult::getUserId)
                .collect(Collectors.toSet());
        return (long) uniqueUserIds.size();
    }

    public List<Options> getOptionsByVoteId(Long voteId) {
        return optionRepository.findByVoteIdWithResults(voteId);
    }

    public int countVotesByOptionNumber(Long voteId, Long optionNumber) {
        return voteResultRepository.countByVoteIdAndOptionNumber(voteId, optionNumber).intValue();
    }

    public Map<Long, Long> getResultCountByVoteIdGrouped(Long voteId) {
        return voteResultRepository.findByVoteId(voteId).stream()
                .collect(Collectors.groupingBy(VoteResult::getOptionNumber, Collectors.counting()));
    }

    public boolean checkVotePassword(Long voteId, String password) {
        Vote vote = voteRepository.findById(voteId).orElse(null);
        return vote != null && password != null && password.equals(vote.getVotePassword());
    }

    public VoteDTO convertToDTO(Vote vote) {
        return VoteDTO.builder()
                .id(vote.getId())
                .kakaoId(vote.getKakaoId())
                .votePassword(vote.getVotePassword())
                .meetId(vote.getMeet() != null ? vote.getMeet().getId() : null)
                .voteType(vote.getVoteType())
                .endTime(vote.getEndTime())
                .allowMultipleVotes(vote.getAllowMultipleVotes())
                .maxOptions(vote.getMaxOptions())
                .title(vote.getTitle())
                .formattedCreatedDate(vote.getFormattedCreatedDate())
                .updYn(vote.getUpdYn())
                .delYn(vote.getDelYn())
                .createdDate(vote.getCreatedDate())
                .updatedDate(vote.getUpdatedDate())
                .build();
    }

    public Vote convertToEntity(VoteDTO voteDTO) {
        Meet meet = null;
        if (voteDTO.getMeetId() != null) {
            meet = meetRepository.findById(voteDTO.getMeetId())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid meet ID: " + voteDTO.getMeetId()));
        }

        return Vote.builder()
                .id(voteDTO.getId())
                .kakaoId(voteDTO.getKakaoId())
                .votePassword(voteDTO.getVotePassword())
                .meet(meet)
                .voteType(voteDTO.getVoteType())
                .endTime(voteDTO.getEndTime())
                .allowMultipleVotes(voteDTO.getAllowMultipleVotes())
                .maxOptions(voteDTO.getMaxOptions())
                .title(voteDTO.getTitle())
                .formattedCreatedDate(voteDTO.getFormattedCreatedDate())
                .updYn("Y")
                .delYn("N")
                .createdDate(voteDTO.getCreatedDate())
                .updatedDate(voteDTO.getUpdatedDate())
                .build();
    }

    public VoteDTO getVoteDTOById(Long id) {
        Vote vote = voteRepository.findById(id).orElseThrow(() -> new RuntimeException("Vote not found"));
        return convertToDTO(vote);
    }
}