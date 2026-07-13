package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

@Controller
@RequiredArgsConstructor
@RequestMapping("/coll")
public class CollectionController {

    private final CollectionService collectionService;

    private final BasicService basicService;

    private final TaskService taskService;

    private final ScheduleService scheduleService;

    private final TodoService todoService;

    private final VoteService voteService;


    @PostMapping("/insert")
    @ResponseBody
    public long insertColl(@RequestParam("timeline_col") String timeline_col,
                           @RequestParam("timeline_no") Long timeline_no,
                           @AuthenticationPrincipal UserDetailsImpl userDetails) {

        String actorMemberId = userDetails.getUsername();
        TimeLine timeLine = getTimeLine(timeline_col, timeline_no, actorMemberId);
        long coll_no = collectionService.insertColl(actorMemberId, timeLine);

        return coll_no;


    }

    @PostMapping("/delete")
    @ResponseBody
    public int deleteColl(@RequestParam("timeline_col") String timeline_col,
                          @RequestParam("timeline_no") Long timeline_no,
                          @AuthenticationPrincipal UserDetailsImpl userDetails) {

        String actorMemberId = userDetails.getUsername();
        TimeLine timeLine = getTimeLine(timeline_col, timeline_no, actorMemberId);
        collectionService.removeColl(actorMemberId, timeLine);

        return 1;
    }



    @GetMapping("/collArticle")
    public String colArticle(@AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) {
        var member = userDetails.getMember();

        List<TimeLine> myCollList = collectionService.getMyCollList(member.getMem_no());

        model.addAttribute("timeLineList", myCollList);
        model.addAttribute("artKind", "coll");
        model.addAttribute("member", member);

        return "collection_article";

    }

    @GetMapping("/myArticle")
    public String myArticle(@AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) {
        var member = userDetails.getMember();

        List<TimeLine> myTimeLineList = collectionService.getMyTimeLineList(member.getMem_no());

        model.addAttribute("timeLineList", myTimeLineList);
        model.addAttribute("artKind", "my");
        model.addAttribute("member", member);

        return "collection_article";

    }

    private TimeLine getTimeLine(String timeline_col, Long timeline_no, String actorMemberId) {
        TimeLine timeLine = new TimeLine();

        switch (timeline_col) {
            case "basic_no" -> timeLine.setBasic(basicService.getBasicDetailForMember(timeline_no, actorMemberId));
            case "task_no" -> timeLine.setTask(taskService.getTaskDetailForMember(timeline_no, actorMemberId));
            case "schd_no" -> timeLine.setSchedule(scheduleService.getSchdDetailForMember(timeline_no, actorMemberId));
            case "todo_no" -> timeLine.setTodo(todoService.getTodoDetailForMember(timeline_no, actorMemberId));
            case "vote_no" -> timeLine.setVote(voteService.getVoteDetailForMember(timeline_no, actorMemberId));
            default -> throw new java.util.NoSuchElementException("Not Found Timeline");
        }

        return timeLine;
    }
}
