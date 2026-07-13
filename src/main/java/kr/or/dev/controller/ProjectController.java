package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.member.CurrentMemberView;
import kr.or.dev.dto.project.ProjectUpdateDto;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Controller
@RequiredArgsConstructor
@RequestMapping("/pro")
public class ProjectController {

    private final MemberService memberService;

    private final ProjectService projectService;

    private final BasicService basicService;

    private final TaskService taskService;

    private final TodoService todoService;

    private final ScheduleService scheduleService;

    private final VoteService voteService;

    private final KindService kindService;

    private final BoxService boxService;

    @GetMapping("/main")
    public String proMain(@AuthenticationPrincipal UserDetailsImpl userDetails,
                          @ModelAttribute("currentMember") CurrentMemberView currentMember,
                          HttpSession session, Model model) {
        String mem_id = authenticatedMemberId(userDetails);

        Member member = memberService.getMemberDetail(mem_id);

        List<Member> memAllList = memberService.getMemAllList();
        memAllList.remove(member);

        List<Member> memProMemList = memberService.getMemProMemList(member.getMem_no());
        memProMemList.remove(member);

        List<Kind> kindAllList = kindService.getKindAllList();

        List<Project> activeProjectList = projectService.getActiveProjectsForMember(mem_id);
        activeProjectList.forEach(project -> {
            if (currentMember.hasImportantProject(project.getPro_no())) {
                project.setImp_chk();
            }
        });

        session.setAttribute("kindList", kindAllList);
        session.setAttribute("memAllList", memAllList);
        session.setAttribute("memProMemList", memProMemList);
        model.addAttribute("projectList", activeProjectList);


        return "project/main";
    }

    @GetMapping("/detail/{pro_no}")
    public String detailPro(@PathVariable("pro_no") Long pro_no,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            @ModelAttribute("currentMember") CurrentMemberView currentMember,
                            Model model) {
        String actorMemberId = authenticatedMemberId(userDetails);
        Project project = projectService.getProDetailForMember(pro_no, actorMemberId);

        Member member = memberService.getMemberDetail(actorMemberId);

        List<TimeLine> timeLineList = new ArrayList<>();

        List<TimeLine> basicProList = basicService.getBasicProList(pro_no, member);
        List<TimeLine> taskProList = taskService.getTaskProList(pro_no, member);
        List<TimeLine> schdProList = scheduleService.getSchdProList(pro_no, member);
        List<TimeLine> todoProList = todoService.getTodoProList(pro_no, member);
        List<TimeLine> voteProList = voteService.getVoteProList(pro_no, member);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
        LocalDateTime today = LocalDateTime.now();

        for (TimeLine timeLine : todoProList) {
            timeLine.getTodo().getTodoItemList().forEach(todoItem -> {
                LocalDateTime day = LocalDateTime.parse(todoItem.getTi_date() + " 01:00:00.001", formatter);

                int compare = day.compareTo(today);

                if(compare > 0){
                    todoItem.setFinish(true);
                }else {
                    todoItem.setFinish(false);
                }
            });
        }

        timeLineList.addAll(basicProList);
        timeLineList.addAll(taskProList);
        timeLineList.addAll(schdProList);
        timeLineList.addAll(todoProList);
        timeLineList.addAll(voteProList);

        Collections.sort(timeLineList);

        model.addAttribute("project", project);
        model.addAttribute("timeLineList", timeLineList);
        model.addAttribute("currentDate", LocalDateTime.now());
        model.addAttribute("projectBoxNos", boxService.getBoxNosContainingProject(actorMemberId, pro_no));

        return "project/project";
    }

    @GetMapping("/all")
    public String allPro(@AuthenticationPrincipal UserDetailsImpl userDetails,
                         @ModelAttribute("currentMember") CurrentMemberView currentMember,
                         Model model) {

        List<Project> activeProjectList = projectService.getActiveProjectsForMember(authenticatedMemberId(userDetails));

        activeProjectList.forEach(project -> {
            if (currentMember.hasImportantProject(project.getPro_no())) {
                project.setImp_chk();
            }
        });

        model.addAttribute("projectList", activeProjectList);
        model.addAttribute("what", "전체 ");

        return "projectList";
    }

    @PostMapping("/insert")
    public String insertPro(@RequestParam("pro_name") String pro_name,
                            @RequestParam("kind_no") Long kind_no,
                            @RequestParam("pro_cont") String pro_cont,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            Model model) {

        Kind kind = kindService.getKindDetail(kind_no);

        Member member = memberService.getMemberDetail(authenticatedMemberId(userDetails));

        long pro_no = projectService.insertPro(Project.builder()
                .pro_name(pro_name)
                .pro_cont(pro_cont)
                .kind(kind)
                .member(member)
                .build());

        model.addAttribute("message", "프로젝트가 추가되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + pro_no);

        return "alertMessage";
    }

    @PostMapping("/update")
    public String updatePro(ProjectUpdateDto projectUpdateDto,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            Model model) {

        projectService.updatePro(projectUpdateDto, authenticatedMemberId(userDetails));

        model.addAttribute("message", "프로젝트가 수정되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + projectUpdateDto.getPro_no());

        return "alertMessage";
    }

    @PostMapping("/deleteProUser")
    public String deleteProUser(@RequestParam("pro_no") Long pro_no,
                                @AuthenticationPrincipal UserDetailsImpl userDetails,
                                Model model) {
        projectService.leaveProject(pro_no, authenticatedMemberId(userDetails));

        model.addAttribute("message", "나가기 되었습니다.");
        model.addAttribute("searchUrl", "/pro/main");

        return "alertMessage";

    }

    @PostMapping("/delete")
    public String deletePro(@RequestParam("pro_no") Long pro_no,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            Model model) {

        projectService.deletePro(pro_no, authenticatedMemberId(userDetails));

        model.addAttribute("message", "프로젝트가 삭제되었습니다.");
        model.addAttribute("searchUrl", "/pro/main");

        return "alertMessage";
    }

    @PostMapping("/colorUpdate")
    @ResponseBody
    public long colorUpdate(@RequestParam("pro_no") Long pro_no,
                           @RequestParam("pro_color") String pro_color,
                           @AuthenticationPrincipal UserDetailsImpl userDetails) {

        projectService.updateColor(pro_no, pro_color, authenticatedMemberId(userDetails));

        return pro_no;
    }

    @PostMapping("/invite")
    public String invite(@RequestParam("pro_no") Long pro_no,
                         @RequestParam("mem_id") List<String> mem_idList,
                         @AuthenticationPrincipal UserDetailsImpl userDetails,
                         Model model) {


        projectService.addProjectMember(pro_no, mem_idList, authenticatedMemberId(userDetails));

        model.addAttribute("message", "프로젝트에 초대하였습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + pro_no);

        return "alertMessage";

    }

    private String authenticatedMemberId(UserDetailsImpl userDetails) {
        return userDetails.getUsername();
    }

}
