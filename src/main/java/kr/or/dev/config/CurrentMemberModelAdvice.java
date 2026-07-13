package kr.or.dev.config;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.member.CurrentMemberView;
import kr.or.dev.service.CurrentMemberViewService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(annotations = Controller.class)
@RequiredArgsConstructor
public class CurrentMemberModelAdvice {

    private final CurrentMemberViewService currentMemberViewService;

    @ModelAttribute("currentMember")
    public CurrentMemberView currentMember(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDetailsImpl userDetails)) {
            return null;
        }
        try {
            return currentMemberViewService.load(userDetails.getUsername());
        } catch (IllegalArgumentException exception) {
            return new CurrentMemberView(
                    userDetails.getMember().getMem_no(),
                    userDetails.getUsername(),
                    userDetails.getMember().getMem_nick(),
                    java.util.List.of(),
                    java.util.List.of(),
                    java.util.Set.of(),
                    java.util.List.of()
            );
        }
    }
}
