package com.example.vote.controller;

import org.springframework.web.servlet.view.RedirectView;
import org.springframework.http.HttpStatus;
import com.example.vote.common.EditAuth;
import com.example.vote.dto.MeetDTO;
import com.example.vote.dto.VoteDTO;
import com.example.vote.entity.Options;
import com.example.vote.entity.Vote;
import com.example.vote.service.MeetService;
import com.example.vote.service.VisitorService;
import com.example.vote.service.VoteService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
@RequiredArgsConstructor
@Slf4j
public class VoteController {
    @Autowired
    private VoteService voteService;

    @Autowired
    private MeetService meetService;

    private final VisitorService visitorService;

    // 소개·문의·개인정보는 메인 한 곳에서 관리함 (영구 이동)
    @GetMapping({"/about", "/contact", "/privacy-policy"})
    public RedirectView legalPage(HttpServletRequest request) {
        RedirectView view = new RedirectView("https://binaryworld.kr" + request.getRequestURI());
        view.setStatusCode(HttpStatus.MOVED_PERMANENTLY);
        return view;
    }

    // 공개 투표 목록 조회
    @GetMapping("/")
    public String publicListVotes(@RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "10") int size,
                                  @RequestParam(defaultValue = "latest") String sort,
                                  Model model,
                                  HttpSession session,
                                  HttpServletRequest request,
                                  HttpServletResponse response) {

        Page<Vote> votePage = voteService.getPagedPublicVotes(page, size, sort);
        Map<Long, Long> voteResults = new HashMap<>();

        for (Vote vote : votePage.getContent()) {
            Long voteId = vote.getId();
            Long uniqueUserCount = voteService.getUniqueUserCountByVoteId(voteId);
            voteResults.put(voteId, uniqueUserCount);
        }

        model.addAttribute("votes", votePage.getContent());
        model.addAttribute("voteResults", voteResults);
        model.addAttribute("currentPage", votePage.getNumber());
        model.addAttribute("totalPages", votePage.getTotalPages());

        model.addAttribute("currentSort", sort);

        List<MeetDTO> meets = meetService.getAllMeets();
        model.addAttribute("meets", meets);

        session.setAttribute("dummy", "dummyValue");
        visitorService.countVisitIfNeeded(request, response, "vote");
        return "voteList";
    }

    // 투표 생성 화면 조회
    @GetMapping("/vote/create")
    public String createVoteForm(@RequestParam(required = false) String voteType, Model model,@RequestParam(required = false) Long meetId) {
        VoteDTO vote = new VoteDTO();
        vote.setMeetId(meetId);

        model.addAttribute("vote", vote);
        model.addAttribute("voteType", voteType);
        return "createVote";
    }

    // 투표 수정 화면 조회
    @GetMapping("/vote/edit/{id}")
    public String editVoteForm(@PathVariable Long id, Model model, HttpSession session) {
        EditAuth.require(session, EditAuth.voteKey(id));
        VoteDTO voteDTO = voteService.getVoteDTOById(id);
        // 비밀번호는 화면에 내려보내지 않음
        voteDTO.setVotePassword(null);

        List<Options> options = voteService.getOptionsByVoteId(id);

        model.addAttribute("vote", voteDTO);
        model.addAttribute("options", options);
        return "editVote";
    }

    // 투표 생성하기
    @PostMapping("/vote")
    public String createVote(@ModelAttribute VoteDTO voteDTO, @RequestParam List<String> options, @RequestParam(required = false) String voteType, Model model, Long meetId) {
        if (voteDTO.getAllowMultipleVotes() == null) {
            voteDTO.setAllowMultipleVotes(false);
        }

        if ("PRIVATE".equals(voteType)) {
            voteDTO.setVoteType(Vote.VoteType.PRIVATE);
            voteService.createVote(voteDTO, options);
            voteDTO.setMeetId(meetId);
            return "redirect:/meet/" + meetId;
        } else {
            voteDTO.setVoteType(Vote.VoteType.PUBLIC);
            voteService.createVote(voteDTO, options);
            return "redirect:/";
        }
    }

    // 투표 수정
    @PostMapping("/vote/update/{id}")
    @Transactional
    public String updateVote(@PathVariable Long id, @ModelAttribute VoteDTO voteDTO, @RequestParam List<String> options, HttpSession session) {
        EditAuth.require(session, EditAuth.voteKey(id));

        // 종류·모임·작성자는 폼 값 말고 기존 값 그대로 씀
        Vote vote = voteService.updateVote(id, voteDTO, options);

        if (vote.getVoteType() == Vote.VoteType.PUBLIC || vote.getMeet() == null) {
            return "redirect:/";
        } else {
            return "redirect:/meet/" + vote.getMeet().getId();
        }
    }

    // 투표 화면 조회
    @GetMapping("/vote/{id}")
    public String vote(@PathVariable Long id, Model model, @RequestParam(required = false) String error) {
        Vote vote = voteService.getVoteById(id);
        List<Options> options = voteService.getOptionsByVoteId(id);
        model.addAttribute("vote", vote);
        model.addAttribute("options", options);
        if (error != null) {
            model.addAttribute("error", error);
        }
        return "vote";
    }

    // 투표 삭제
    @PostMapping("/vote/delete/{id}")
    public String deleteVote(@PathVariable Long id, HttpSession session) {
        EditAuth.require(session, EditAuth.voteKey(id));
        Vote vote = voteService.getVoteById(id);
        Long meetId = vote.getMeet() != null ? vote.getMeet().getId() : null;

        voteService.deleteVote(id);
        EditAuth.clear(session, EditAuth.voteKey(id));

        if (vote.getVoteType() == Vote.VoteType.PUBLIC) {
            return "redirect:/";
        } else {
            return "redirect:/meet/" + meetId;
        }
    }

    // 투표하기
    @PostMapping("/vote/{id}")
    public String submitVote(@PathVariable Long id, @RequestParam List<Long> optionNumbers, HttpServletRequest request, HttpServletResponse response, Model model) {
        String sessionId = getSessionIdFromCookie(request);

        if (sessionId == null) {
            sessionId = UUID.randomUUID().toString();
            setSessionIdCookie(response, sessionId);
            log.debug("Generated new session ID: " + sessionId);
        } else {
            log.debug("Using existing session ID: " + sessionId);
        }

        Vote vote = voteService.getVoteById(id);
        Long meetId = vote.getMeet() != null ? vote.getMeet().getId() : null;

        try {
            if (vote.getAllowMultipleVotes()) {
                log.debug("Multiple votes allowed. Voting with session ID: " + sessionId);
                voteService.voteMultiple(id, optionNumbers, sessionId);
            } else {
                if (optionNumbers.size() > 1) {
                    throw new IllegalArgumentException("중복 투표가 허용되지 않습니다.");
                }
                log.debug("Single vote allowed. Voting with session ID: " + sessionId);
                voteService.vote(id, optionNumbers.get(0), sessionId);
            }
        } catch (IllegalArgumentException e) {
            log.error("Voting error: " + e.getMessage());
            return "redirect:/vote/" + id + "?error=" + e.getMessage();
        }

        return "redirect:/vote/results/" + id;

//        if (vote.getVoteType() == Vote.VoteType.PUBLIC) {
//            return "redirect:/";
//        } else {
//            return "redirect:/meet/" + meetId;
//        }

    }

    // 투표 결과 화면 조회
    @GetMapping("/vote/results/{id}")
    public String viewVoteResults(@PathVariable Long id, Model model) {
        Vote vote = voteService.getVoteById(id);
        List<Options> options = new ArrayList<>(voteService.getOptionsByVoteId(id));
        Map<Long, Long> results = voteService.getResultCountByVoteIdGrouped(id);

        Long totalParticipants = voteService.getUniqueUserCountByVoteId(id);

        long totalVotesCast = 0;
        for (Long count : results.values()) {
            totalVotesCast += count;
        }

        options.sort((a, b) -> {
            long ca = results.getOrDefault(a.getOptionNumber(), 0L);
            long cb = results.getOrDefault(b.getOptionNumber(), 0L);
            int byCount = Long.compare(cb, ca);
            if (byCount != 0) {
                return byCount;
            }
            return Long.compare(
                    a.getOptionNumber() != null ? a.getOptionNumber() : 0L,
                    b.getOptionNumber() != null ? b.getOptionNumber() : 0L
            );
        });

        Options winner = null;
        boolean winnerTied = false;
        double winnerPercent = 0;
        if (totalVotesCast > 0 && !options.isEmpty()) {
            winner = options.get(0);
            long winnerCount = results.getOrDefault(winner.getOptionNumber(), 0L);
            winnerPercent = winnerCount * 100.0 / totalVotesCast;
            if (options.size() > 1) {
                long secondCount = results.getOrDefault(options.get(1).getOptionNumber(), 0L);
                winnerTied = winnerCount == secondCount;
            }
        }

        List<String> colorPalette = Arrays.asList(
                "#e11d48", "#f59e0b", "#6366f1", "#0d9488", "#db2777",
                "#ea580c", "#4f46e5", "#be123c", "#14b8a6", "#a1a1aa",
                "#fb7185", "#fbbf24", "#818cf8", "#2dd4bf", "#f472b6",
                "#f43f5e", "#d97706", "#8b5cf6", "#06b6d4", "#71717a",
                "#e11d48", "#f59e0b", "#6366f1", "#0d9488", "#db2777",
                "#ea580c", "#4f46e5", "#be123c", "#14b8a6", "#a1a1aa"
        );

        model.addAttribute("colorPalette", colorPalette);
        model.addAttribute("vote", vote);
        model.addAttribute("options", options);
        model.addAttribute("results", results);
        model.addAttribute("totalParticipants", totalParticipants);
        model.addAttribute("totalVotes", totalVotesCast);
        model.addAttribute("winner", winner);
        model.addAttribute("winnerPercent", winnerPercent);
        model.addAttribute("winnerTied", winnerTied);
        return "voteResults";
    }

    private String getSessionIdFromCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("VOTE_SESSION_ID".equals(cookie.getName())) {
                    log.debug("Found session ID in cookie: " + cookie.getValue());
                    return cookie.getValue();
                }
            }
        }
        log.debug("No session ID found in cookies.");
        return null;
    }

    private void setSessionIdCookie(HttpServletResponse response, String sessionId) {
        Cookie cookie = new Cookie("VOTE_SESSION_ID", sessionId);

        cookie.setPath("/");
        cookie.setMaxAge(60 * 60 * 24 * 365); // 1년 동안 유효
        response.addCookie(cookie);
        log.debug("Set session ID cookie: " + sessionId);
    }

    @PostMapping("/vote/checkPassword")
    @ResponseBody
    public Map<String, Object> checkVotePassword(@RequestBody Map<String, String> params, HttpSession session) {
        Long voteId = Long.parseLong(params.get("voteId"));
        String password = params.get("password");

        boolean isPasswordCorrect = voteService.checkVotePassword(voteId, password);
        // 맞으면 이 투표 수정·삭제를 잠깐 허용함
        if (isPasswordCorrect) {
            EditAuth.mark(session, EditAuth.voteKey(voteId));
        }
        Map<String, Object> response = new HashMap<>();
        response.put("success", isPasswordCorrect);

        return response;
    }
}