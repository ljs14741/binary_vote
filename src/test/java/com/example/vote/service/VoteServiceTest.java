package com.example.vote.service;

import com.example.vote.dto.VoteDTO;
import com.example.vote.entity.Vote;
import com.example.vote.repository.MeetRepository;
import com.example.vote.repository.OptionRepository;
import com.example.vote.repository.VoteRepository;
import com.example.vote.repository.VoteResultRepository;
import org.junit.jupiter.api.Test;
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
}
