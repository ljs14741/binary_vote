package com.example.vote.controller;

import com.example.vote.common.EditAuth;
import com.example.vote.dto.MeetDTO;
import com.example.vote.entity.Vote;
import com.example.vote.repository.MeetRepository;
import com.example.vote.service.MeetService;
import com.example.vote.service.VoteService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/meet")
@Slf4j
@RequiredArgsConstructor
public class MeetController {

    @Autowired
    private MeetService meetService;

    @Autowired
    private VoteService voteService;

    @Autowired
    private MeetRepository meetRepository;

    @GetMapping("/new")
    public String createMeetForm(Model model) {
        model.addAttribute("meet", new MeetDTO());
        return "createMeet";
    }

    @PostMapping("/new")
    public String createMeet(@ModelAttribute MeetDTO meetDTO, Model model) {
        MeetDTO savedMeet = meetService.createMeet(meetDTO);
        model.addAttribute("meet", savedMeet);
        return "redirect:/meet/privateVoteList";
    }

    @GetMapping("/list")
    public String getAllMeets(Model model) {
        List<MeetDTO> meets = meetService.getAllMeets();
        model.addAttribute("meets", meets);
        return "meetList";
    }

    @GetMapping("/privateVoteList")
    public String getAllPrivateMeets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        var meetsPage = meetService.getPagedMeets(page, size);
        model.addAttribute("meets", meetsPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", Math.max(meetsPage.getTotalPages(), 1));
        return "privateVoteList";
    }

    // 모임 참여
    @GetMapping("/{id}")
    public String getMeetById(@PathVariable Long id, Model model, HttpSession session) {
        Optional<MeetDTO> optionalMeet = meetService.getMeetById(id);
        if (optionalMeet.isPresent()) {
            MeetDTO meet = optionalMeet.get();
            String sessionPassword = (String) session.getAttribute("meetPassword");
            if (meet.getMeetPassword().equals(sessionPassword)) {
                model.addAttribute("meet", meet);
                List<Vote> votes = voteService.getAllPrivateVotes(id);
                Map<Long, Long> voteResults = new HashMap<>();

                for (Vote vote : votes) {
                    Long voteId = vote.getId();
                    Long uniqueUserCount = voteService.getUniqueUserCountByVoteId(voteId);
                    voteResults.put(voteId, uniqueUserCount);
                }

                model.addAttribute("votes", votes);
                model.addAttribute("voteResults", voteResults);
                return "privateVoteRoom";
            } else {
                model.addAttribute("error", "비밀번호가 필요합니다.");
                return "redirect:/privateVoteList";
            }
        }
        return "redirect:/privateVoteList";
    }

    @PostMapping("/join")
    public String joinMeet(@RequestParam Long meetId, @RequestParam String password, Model model, HttpSession session) {
        Optional<MeetDTO> optionalMeet = meetService.getMeetById(meetId);
        if (optionalMeet.isPresent()) {
            MeetDTO meet = optionalMeet.get();
            if (meet.getMeetPassword().equals(password)) {
                session.setAttribute("meetPassword", password);
                model.addAttribute("meet", meet);
                List<Vote> votes = voteService.getAllPrivateVotes(meetId);
                Map<Long, Long> voteResults = new HashMap<>();

                for (Vote vote : votes) {
                    Long voteId = vote.getId();
                    Long uniqueUserCount = voteService.getUniqueUserCountByVoteId(voteId);
                    voteResults.put(voteId, uniqueUserCount);
                }

                model.addAttribute("votes", votes);
                model.addAttribute("voteResults", voteResults);
                return "redirect:/meet/" + meetId;
            } else {
                model.addAttribute("error", "비밀번호가 틀렸습니다.");
                return "redirect:/meet/privateVoteList"; // 비밀번호가 틀렸을 경우 경고창을 표시하고 리디렉트
            }
        }
        return "redirect:/meet/privateVoteList";
    }


    // 모임 수정
    @GetMapping("/edit/{id}")
    public String editMeetForm(@PathVariable Long id, Model model, HttpSession session) {
        EditAuth.require(session, EditAuth.meetKey(id));
        // 비밀번호는 화면에 내려보내지 않음
        meetService.getMeetById(id).ifPresent(meet -> {
            meet.setCreatedPassword(null);
            meet.setMeetPassword(null);
            model.addAttribute("meet", meet);
        });
//        Optional<MeetDTO> optionalMeet = meetService.getMeetById(id);
//
//        MeetDTO meet = optionalMeet.get();
//        model.addAttribute("meet", meet);

        return "editMeet";
    }

    // 모임 수정
    @PostMapping("/edit/{id}")
    public String editMeet(@PathVariable Long id, @ModelAttribute MeetDTO meetDTO, HttpSession session) {
        EditAuth.require(session, EditAuth.meetKey(id));
        meetService.updateMeet(id, meetDTO);
        return "redirect:/meet/privateVoteList";
    }

    // 모임 삭제
    @PostMapping("/delete/{id}")
    public String deleteMeet(@PathVariable Long id, HttpSession session) {
        EditAuth.require(session, EditAuth.meetKey(id));
        meetService.deleteMeet(id);
        EditAuth.clear(session, EditAuth.meetKey(id));
        return "redirect:/meet/privateVoteList";
    }

    @PostMapping("/checkPassword")
    @ResponseBody
    public Map<String, Object> checkPassword(@RequestBody Map<String, String> params, HttpSession session) {
        Long meetId = Long.parseLong(params.get("meetId"));
        String password = params.get("password");
        // admin 이면 수정·삭제용 관리자 비밀번호, 아니면 참가 비밀번호 확인
        boolean admin = "admin".equals(params.get("purpose"));

        Optional<MeetDTO> optionalMeet = meetService.getMeetById(meetId);
        Map<String, Object> response = new HashMap<>();

        boolean success = false;
        if (optionalMeet.isPresent() && password != null) {
            MeetDTO meet = optionalMeet.get();
            String expected = admin ? meet.getCreatedPassword() : meet.getMeetPassword();
            success = password.equals(expected);
        }
        if (success && admin) {
            EditAuth.mark(session, EditAuth.meetKey(meetId));
        }
        response.put("success", success);

        return response;
    }

    @Scheduled(fixedRate = 60000) // 매 분마다 실행
    public void checkAndDeleteExpiredMeetings() {
        meetService.deleteExpiredMeets();
    }
}