package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.member.Member;
import kr.or.dev.service.ImportantService;
import kr.or.dev.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
@RequestMapping("/imp")
public class ImportantController {

    private final ImportantService importantService;

    private final MemberService memberService;

    @GetMapping("/list")
    public String impProList(@AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) {

        String mem_id = userDetails.getMember().getMem_id();
        Member member = memberService.getMemberDetail(mem_id);

        model.addAttribute("member", member);

        return "project/impProList";
    }

    @PostMapping("/insert")
    @ResponseBody
    public int insertImp(@RequestParam("pro_no") Long pro_no,
                         @AuthenticationPrincipal UserDetailsImpl userDetails) {
        importantService.addImportantProject(pro_no, userDetails.getMember().getMem_id());
        return 1;
    }

    @PostMapping("/delete")
    @ResponseBody
    public int deleteImp(@RequestParam("pro_no") Long pro_no,
                         @AuthenticationPrincipal UserDetailsImpl userDetails) {
        importantService.removeImportantProject(pro_no, userDetails.getMember().getMem_id());
        return 1;
    }

}
