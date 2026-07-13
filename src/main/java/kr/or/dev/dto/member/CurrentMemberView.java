package kr.or.dev.dto.member;

import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Getter
public final class CurrentMemberView {

    private final Long memNo;
    private final String memId;
    private final String memNick;
    private final List<BoxView> boxes;
    private final List<NotificationView> notifications;
    private final Set<Long> importantProjectNos;
    private final List<PartnerView> partners;

    public CurrentMemberView(Long memNo, String memId, String memNick,
                             List<BoxView> boxes, List<NotificationView> notifications,
                             Set<Long> importantProjectNos, List<PartnerView> partners) {
        this.memNo = memNo;
        this.memId = memId;
        this.memNick = memNick;
        this.boxes = List.copyOf(boxes);
        this.notifications = List.copyOf(notifications);
        this.importantProjectNos = Set.copyOf(importantProjectNos);
        this.partners = List.copyOf(partners);
    }

    public boolean hasImportantProject(Long projectNo) {
        return importantProjectNos.contains(projectNo);
    }

    public record BoxView(Long boxNo, String boxName) {
    }

    public record NotificationView(String applyMemberId, String content, LocalDateTime occurredAt,
                                   boolean pendingPartner) {
    }

    public record PartnerView(MemberView member) {
    }

    public record MemberView(Long memNo, String memId, String memNick) {
    }
}
