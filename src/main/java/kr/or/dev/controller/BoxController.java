package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.box.BoxProjectListDto;
import kr.or.dev.dto.box.BoxUpdateDto;
import kr.or.dev.entity.group.box.Box;
import kr.or.dev.entity.member.Member;
import kr.or.dev.service.BoxService;
import kr.or.dev.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
@RequiredArgsConstructor
public class BoxController {

    private final BoxService boxService;

    private final MemberService memberService;

    @PostMapping("/box/insert")
    public String boxInsert(@RequestParam("box_name") String box_name,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            Model model) {

        Member member = memberService.getMemberDetail(userDetails.getUsername());


        boxService.insertBox(Box.builder()
                .box_name(box_name)
                .member(member)
                .build());

        model.addAttribute("message", "보관함이 추가되었습니다.");
        model.addAttribute("searchUrl", "/pro/main");

        return "alertMessage";
    }

    @PostMapping("/box/update")
    public String boxUpdate(BoxUpdateDto boxUpdateDto,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            Model model) {

        boxService.updateBox(boxUpdateDto, userDetails.getUsername());

        model.addAttribute("message", "보관함이 수정되었습니다.");
        model.addAttribute("searchUrl", "/pro/main");

        return "alertMessage";
    }

    @PostMapping("/box/delete")
    public String boxDelete(@RequestParam("box_no") Long box_no,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            Model model) {
        boxService.deleteBox(box_no, userDetails.getUsername());

        model.addAttribute("message", "보관함이 삭제되었습니다.");
        model.addAttribute("searchUrl", "/pro/main");

        return "alertMessage";
    }

    @GetMapping("/boxPro/list")
    public String boxProList(@RequestParam("box_no") Long box_no,
                             @AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) {
        BoxProjectListDto boxProjectList = boxService.getBoxDetail(box_no, userDetails.getUsername());

        model.addAttribute("projectList", boxProjectList.projects());
        model.addAttribute("what", boxProjectList.boxName() + " 보관함 ");

        return "projectList";
    }

    @PostMapping("/boxPro/insert")
    public String boxProInsert(@RequestParam("box_no") Long box_no,
                               @RequestParam("pro_no") Long pro_no,
                               @AuthenticationPrincipal UserDetailsImpl userDetails) {

        boxService.addProject(box_no, pro_no, userDetails.getUsername());

        return "redirect:/pro/main";
    }

    @PostMapping("/boxPro/delete")
    public String boxProDelete(@RequestParam("box_no") Long box_no,
                               @RequestParam("pro_no") Long pro_no,
                               @AuthenticationPrincipal UserDetailsImpl userDetails) {

        boxService.delProject(box_no, pro_no, userDetails.getUsername());

        return "redirect:/pro/detail/" + pro_no;
    }


}
