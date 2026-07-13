package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.member.ProfileImageDto;
import kr.or.dev.dto.member.MemberUpdateProfileDto;
import kr.or.dev.entity.member.Member;
import kr.or.dev.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequiredArgsConstructor
@RequestMapping("/mem")
public class MemberController {

    private final MemberService memberService;

    private final PasswordEncoder encoder;

    @GetMapping({"/pic", "/profile"})
    public ResponseEntity<ByteArrayResource> memPic(
            @RequestParam("mem_id") String memberId
    ) {
        ProfileImageDto profile = memberService.getProfileImage(memberId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(profile.contentType()))
                .contentLength(profile.content().length)
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(profile.content()));
    }

    @GetMapping("/ptnChk")
    @ResponseBody
    public Map<String, String> getPhone(@RequestParam("mem_id") String memberId,
                                        @AuthenticationPrincipal UserDetailsImpl userDetails){

        String actorMemberId = userDetails.getUsername();
        Member findMember = memberService.getPrivateMemberDetail(memberId, actorMemberId);

        Map<String, String> map = new HashMap<String, String>();
        map.put("phoneNum", findMember.getMem_phone());
        map.put("ptnResult", Boolean.toString(memberService.isAcceptedPartner(memberId, actorMemberId)));

        return map;
    }

    @GetMapping("memEdit")
    public String memEdit() {
        return "memEdit";
    }

    @PostMapping("/memUpdate")
    public String memUpdate(MemberUpdateProfileDto memberUpdateProfileDto,
                            @RequestParam("mem_pic") MultipartFile mem_pic,
                            @AuthenticationPrincipal UserDetailsImpl userDetails,
                            Model model) throws IOException {

        Member member = memberService.changeProfile(
                memberUpdateProfileDto,
                mem_pic,
                userDetails.getMember().getMem_id()
        );
        userDetails.setMember(member);

        model.addAttribute("message", "회원 정보가 수정되었습니다.");
        model.addAttribute("searchUrl", "/mem/memEdit");

        return "alertMessage";

    }

    @PostMapping("/memPwChk")
    @ResponseBody
    public Map memPwChk(@RequestParam("pw") String pw,
                        @RequestParam("newPw") String newPw,
                        @RequestParam("newPwChk") String newPwChk,
                        @AuthenticationPrincipal UserDetailsImpl userDetails) {

        Map resultMap = new HashMap();

        //  현재 입력된 비밀번호와 db에 저장된 비밀번호 비교
        boolean matches = encoder.matches(pw, userDetails.getMember().getMem_pw());

        if(matches){
            if(!pw.equalsIgnoreCase(newPw)){
                if(newPw.equalsIgnoreCase(newPwChk)){
                    resultMap.put("upd", 1);
                }else {
                    resultMap.put("result", "새 비밀번호가 일치하지 않습니다.");
                }
            }else {
                resultMap.put("result", "현재 비밀번호와 새 비밀번호가 같습니다.");
            }
        }else {
            resultMap.put("result", "현재 비밀번호가 일치하지 않습니다.");
        }

        return resultMap;

    }

    @PostMapping("/memPwUpdate")
    public String memPwUpdate(@RequestParam("newPw") String newPw,
                              @AuthenticationPrincipal UserDetailsImpl userDetails,
                              Model model) {
        
        memberService.changePwLogIn(encoder.encode(newPw), userDetails);

        model.addAttribute("message", "비밀번호가 수정되었습니다.");
        model.addAttribute("searchUrl", "/mem/memEdit");

        return "alertMessage";

    }

    @PostMapping("/memOutPwChk")
    @ResponseBody
    public Map memPwChk(@RequestParam("mem_pw") String mem_pw,
                        @AuthenticationPrincipal UserDetailsImpl userDetails) {

        Map resultMap = new HashMap();

        //  현재 입력된 비밀번호와 db에 저장된 비밀번호 비교
        boolean matches = encoder.matches(mem_pw, userDetails.getMember().getMem_pw());

        if(matches){
            resultMap.put("rem", 1);
        }else {
            resultMap.put("result", "비밀번호가 일치하지 않습니다.");
        }

        return resultMap;

    }

    @PostMapping("/memOut")
    public String memOut(@AuthenticationPrincipal UserDetailsImpl userDetails,
                         HttpServletRequest request,
                         HttpServletResponse response,
                         Model model) {
        memberService.removeMember(userDetails.getMember().getMem_id());
        new SecurityContextLogoutHandler().logout(
                request,
                response,
                SecurityContextHolder.getContext().getAuthentication());

        model.addAttribute("message", "계정이 탈퇴되었습니다.");
        model.addAttribute("searchUrl", "/login/view");

        return "alertMessage";

    }
}
