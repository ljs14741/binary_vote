package com.example.vote.controller;

import com.example.vote.dto.MeetDTO;
import com.example.vote.dto.VoteDTO;
import com.example.vote.service.MeetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 투표 공유 흐름: 만든 직후 내 투표로, 투표·결과 화면 공유 묶음·og, 모임 초대 링크 (H2 로 돌림)
@SpringBootTest
@AutoConfigureMockMvc
class VoteShareFlowTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private VoteController voteController;

    @Autowired
    private MeetService meetService;

    private Long newVoteId(String title, Long meetId, String voteType) {
        VoteDTO dto = new VoteDTO();
        dto.setTitle(title);
        dto.setMeetId(meetId);
        String redirect = voteController.createVote(dto, List.of("부먹", "찍먹", "<b>둘다</b>"), voteType);
        // 만든 직후엔 목록이 아니라 내 투표 화면 + created 표시
        assertTrue(redirect.matches("redirect:/vote/\\d+\\?created=1"), redirect);
        return Long.valueOf(redirect.replaceAll("\\D+", " ").trim().split(" ")[0]);
    }

    private Long newMeet() {
        MeetDTO m = new MeetDTO();
        m.setMeetName("우리 동아리");
        m.setMeetPassword("1234");
        m.setCreatedPassword("9999");
        return meetService.createMeet(m).getId();
    }

    @Test
    void publicVotePagesHaveShareAndOg() throws Exception {
        Long id = newVoteId("탕수육 부먹 찍먹", null, null);

        mvc.perform(get("/vote/" + id + "?created=1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<meta property=\"og:title\" content=\"🗳️ 탕수육 부먹 찍먹\">")))
                .andExpect(content().string(containsString("부먹 vs 찍먹 vs &lt;b&gt;둘다&lt;/b&gt;")))
                .andExpect(content().string(containsString("투표를 만들었어요! 링크를 보내야 표가 모여요")))
                .andExpect(content().string(containsString("class=\"bw-vshare is-strong\"")))
                .andExpect(content().string(containsString("data-url=\"https://vote.binaryworld.kr/vote/" + id + "\"")))
                .andExpect(content().string(not(containsString("<b>둘다</b>"))));

        // created 없이 들어오면 강조 배너 대신 아래쪽 보통 공유 묶음
        mvc.perform(get("/vote/" + id))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("친구들 생각도 물어보기")))
                .andExpect(content().string(containsString("class=\"bw-vshare\"")))
                .andExpect(content().string(not(containsString("class=\"bw-vshare is-strong\""))));

        mvc.perform(get("/vote/results/" + id))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("og:description\" content=\"아직 표가 없어요. 첫 표를 던져 주세요\"")))
                .andExpect(content().string(containsString("나도 투표 만들기")))
                .andExpect(content().string(containsString("href=\"/?sort=popular\"")))
                .andExpect(content().string(containsString("data-results=\"https://vote.binaryworld.kr/vote/results/" + id + "\"")));
    }

    @Test
    void privateVoteSharesMeetLinkWithoutTitleInOg() throws Exception {
        Long meetId = newMeet();
        Long id = newVoteId("회식 장소", meetId, "PRIVATE");

        mvc.perform(get("/vote/" + id + "?created=1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<meta property=\"og:title\" content=\"비공개 모임 투표 | Binary World\">")))
                .andExpect(content().string(not(containsString("og:title\" content=\"🗳️"))))
                .andExpect(content().string(containsString("data-url=\"https://vote.binaryworld.kr/meet/" + meetId + "\"")))
                .andExpect(content().string(containsString("href=\"/meet/" + meetId + "\"")));

        mvc.perform(get("/vote/results/" + id))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("모임에서 새 투표 만들기")))
                .andExpect(content().string(containsString("/vote/create?voteType=PRIVATE&amp;meetId=" + meetId)));
    }

    @Test
    void meetInviteLinkOpensPasswordPrompt() throws Exception {
        Long meetId = newMeet();

        // 비밀번호 안 넣은 친구가 초대 링크를 열면 목록 + 그 모임 안내로
        mvc.perform(get("/meet/" + meetId))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/meet/privateVoteList?join=" + meetId));

        mvc.perform(get("/meet/privateVoteList?join=" + meetId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("초대받은 모임")))
                .andExpect(content().string(containsString("우리 동아리")))
                .andExpect(content().string(not(containsString("1234"))));

        // 없는 모임 번호는 안내 없이 목록만
        mvc.perform(get("/meet/privateVoteList?join=987654321"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("초대받은 모임"))));
    }
}
