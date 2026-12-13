package com.example.vote.service;

import com.example.vote.dto.VoteDTO;
import com.example.vote.dto.VoteResultsResponse;
import com.example.vote.entity.Options;
import com.example.vote.entity.Vote;
import com.example.vote.entity.VoteResult;
import com.example.vote.repository.MeetRepository;
import com.example.vote.repository.OptionRepository;
import com.example.vote.repository.VoteRepository;
import com.example.vote.repository.VoteResultRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoteServiceTest {

    @Mock
    private VoteRepository voteRepository;
    @Mock
    private OptionRepository optionRepository;
    @Mock
    private VoteResultRepository voteResultRepository;
    @Mock
    private MeetRepository meetRepository;

    @InjectMocks
    private VoteService voteService;

    private Vote existing() {
        return Vote.builder().id(5L).votePassword("old1").kakaoId(77L)
                .voteType(Vote.VoteType.PUBLIC).title("예전").build();
    }

    @Test
    void 생성은_폼의_id를_무시함() {
        VoteDTO dto = VoteDTO.builder().id(3138L).title("새 투표").votePassword("pw12")
                .voteType(Vote.VoteType.PUBLIC).allowMultipleVotes(false).build();
        when(voteRepository.save(any(Vote.class))).thenAnswer(inv -> inv.getArgument(0));

        voteService.createVote(dto, List.of("a", "b"));

        ArgumentCaptor<Vote> captor = ArgumentCaptor.forClass(Vote.class);
        verify(voteRepository).save(captor.capture());
        assertNull(captor.getValue().getId());
    }

    @Test
    void 수정때_비밀번호_비우면_기존값_유지() {
        Vote vote = existing();
        when(voteRepository.findById(5L)).thenReturn(Optional.of(vote));
        when(voteRepository.save(any(Vote.class))).thenAnswer(inv -> inv.getArgument(0));
        VoteDTO dto = VoteDTO.builder().title("바뀐 제목").votePassword("").voteType(Vote.VoteType.PRIVATE).kakaoId(1L).build();

        Vote saved = voteService.updateVote(5L, dto, List.of("a"));

        assertEquals("old1", saved.getVotePassword());
        assertEquals("바뀐 제목", saved.getTitle());
        assertEquals(Vote.VoteType.PUBLIC, saved.getVoteType());
        assertEquals(77L, saved.getKakaoId());
    }

    @Test
    void 수정때_비밀번호_넣으면_바뀜() {
        when(voteRepository.findById(5L)).thenReturn(Optional.of(existing()));
        when(voteRepository.save(any(Vote.class))).thenAnswer(inv -> inv.getArgument(0));
        VoteDTO dto = VoteDTO.builder().title("t").votePassword("new9").build();

        assertEquals("new9", voteService.updateVote(5L, dto, List.of("a")).getVotePassword());
    }

    @Test
    void 비밀번호_null이면_실패() {
        when(voteRepository.findById(5L)).thenReturn(Optional.of(existing()));
        assertFalse(voteService.checkVotePassword(5L, null));
        assertTrue(voteService.checkVotePassword(5L, "old1"));
    }

    private VoteResult ballot(long optionNumber, String user) {
        return VoteResult.builder().optionNumber(optionNumber).userId(user).build();
    }

    private Options option(long number, String text) {
        return Options.builder().optionNumber(number).optionText(text).build();
    }

    @Test
    void 중복투표_안되는데_여러개_고르면_코드로_거절() {
        Vote vote = existing();
        vote.setAllowMultipleVotes(false);
        when(voteRepository.findById(5L)).thenReturn(Optional.of(vote));

        VoteRejectedException e = assertThrows(VoteRejectedException.class,
                () -> voteService.submitVote(5L, List.of(1L, 2L), "s1"));
        assertEquals(VoteRejectedException.MULTIPLE_NOT_ALLOWED, e.getCode());
    }

    @Test
    void 이미_투표했으면_코드로_거절() {
        Vote vote = existing();
        vote.setAllowMultipleVotes(true);
        when(voteRepository.findById(5L)).thenReturn(Optional.of(vote));
        when(voteResultRepository.findByVoteIdAndUserId(5L, "s1")).thenReturn(List.of(ballot(1, "s1")));

        VoteRejectedException e = assertThrows(VoteRejectedException.class,
                () -> voteService.submitVote(5L, List.of(1L), "s1"));
        assertEquals(VoteRejectedException.ALREADY_VOTED, e.getCode());
    }

    @Test
    void 결과는_표많은순_같으면_번호순이고_공동1위를_알림() {
        when(voteRepository.findById(5L)).thenReturn(Optional.of(existing()));
        when(optionRepository.findByVoteIdWithResults(5L))
                .thenReturn(List.of(option(1, "가"), option(2, "나"), option(3, "다")));
        when(voteResultRepository.findByVoteId(5L))
                .thenReturn(List.of(ballot(3, "a"), ballot(2, "b"), ballot(3, "c"), ballot(2, "c")));

        VoteResultsResponse r = voteService.getResults(5L);

        assertEquals(List.of("나", "다", "가"), r.options().stream().map(Options::getOptionText).toList());
        assertEquals(4, r.totalVotes());
        assertEquals(3L, r.totalParticipants());
        assertEquals("나", r.winner().getOptionText());
        assertTrue(r.winnerTied());
        assertEquals(50.0, r.winnerPercent());
        assertEquals(30, r.colorPalette().size());
    }

    @Test
    void 표가_없으면_1위_없음() {
        when(voteRepository.findById(5L)).thenReturn(Optional.of(existing()));
        when(optionRepository.findByVoteIdWithResults(5L)).thenReturn(List.of(option(1, "가")));
        when(voteResultRepository.findByVoteId(5L)).thenReturn(List.of());

        VoteResultsResponse r = voteService.getResults(5L);

        assertNull(r.winner());
        assertEquals(0, r.totalVotes());
        assertFalse(r.winnerTied());
    }

    @Test
    void 없는_투표는_404() {
        when(voteRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> voteService.getResults(999L));
        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
    }
}
