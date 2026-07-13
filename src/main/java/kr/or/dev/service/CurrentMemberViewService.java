package kr.or.dev.service;

import kr.or.dev.dto.member.CurrentMemberView;
import kr.or.dev.entity.member.Member;
import kr.or.dev.repository.AlimRepository;
import kr.or.dev.repository.BoxRepository;
import kr.or.dev.repository.ImportantRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CurrentMemberViewService {

    private final MemberRepository memberRepository;
    private final BoxRepository boxRepository;
    private final AlimRepository alimRepository;
    private final ImportantRepository importantRepository;
    private final PartnerRepository partnerRepository;

    @Transactional(readOnly = true)
    public CurrentMemberView load(String memberId) {
        Member member = memberRepository.findByMemId(memberId)
                .orElseThrow(() -> new IllegalArgumentException("Authenticated member does not exist"));

        List<CurrentMemberView.BoxView> boxes = boxRepository.findActiveByMemberId(memberId).stream()
                .map(box -> new CurrentMemberView.BoxView(box.getBox_no(), box.getBox_name()))
                .toList();

        List<CurrentMemberView.NotificationView> notifications = alimRepository.findForNavigation(memberId).stream()
                .map(alim -> new CurrentMemberView.NotificationView(
                        alim.getApply() == null ? null : alim.getApply().getMem_id(),
                        alim.getAlim_cont(),
                        alim.getAlim_time(),
                        alim.getPartner() != null && alim.getAccept_date() == null
                ))
                .toList();

        Set<Long> importantProjectNos = importantRepository.findWithProjectListByMemberId(memberId)
                .map(important -> important.getProjectList().stream()
                        .map(project -> project.getPro_no())
                        .collect(Collectors.toSet()))
                .orElseGet(Set::of);

        List<CurrentMemberView.PartnerView> partners = partnerRepository.findAcceptedPartnersForNavigation(memberId)
                .stream()
                .map(partner -> partner.getPtn_apply().getMem_id().equals(memberId)
                        ? partner.getPtn_accept()
                        : partner.getPtn_apply())
                .map(partner -> new CurrentMemberView.PartnerView(
                        new CurrentMemberView.MemberView(
                                partner.getMem_no(), partner.getMem_id(), partner.getMem_nick()
                        )
                ))
                .toList();

        return new CurrentMemberView(
                member.getMem_no(), member.getMem_id(), member.getMem_nick(),
                boxes, notifications, importantProjectNos, partners
        );
    }
}
