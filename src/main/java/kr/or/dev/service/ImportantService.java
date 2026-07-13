package kr.or.dev.service;

import kr.or.dev.entity.group.important.Important;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.repository.ImportantRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ImportantService {

    private final ImportantRepository importantRepository;

    private final MemberRepository memberRepository;

    private final ProjectRepository projectRepository;

    public Important getImpProList(Long mem_no) {
        Important impProList = importantRepository.getImpProList(mem_no);

        return impProList;
    }

    public Important insertImp(Important important) {
        Important saveImp = importantRepository.save(important);

        Member member = memberRepository.findById(important.getMember().getMem_no()).get();

        member.setImportant(saveImp);

        return saveImp;
    }

    public void addImpProject(Long mem_no, Project project) {
        Important impProList = importantRepository.getImpProList(mem_no);
        impProList.addImpProject(project);
    }

    public void removeImpProject(Long mem_no, Project project) {
        Important impProList = importantRepository.getImpProList(mem_no);
        impProList.removeImpProject(project);
    }

    public void addImportantProject(Long projectNo, String actorMemberId) {
        Member actor = memberRepository.findByMemId(actorMemberId)
                .orElseThrow(() -> new java.util.NoSuchElementException("Not Found Member"));
        Project project = requireVisibleProject(projectNo, actorMemberId);
        Important important = importantRepository.getImpProList(actor.getMem_no());
        if (important == null) {
            important = importantRepository.save(Important.builder().member(actor).build());
            actor.setImportant(important);
        }
        if (!important.getProjectList().contains(project)) {
            important.addImpProject(project);
        }
    }

    public void removeImportantProject(Long projectNo, String actorMemberId) {
        Member actor = memberRepository.findByMemId(actorMemberId)
                .orElseThrow(() -> new java.util.NoSuchElementException("Not Found Member"));
        Project project = requireVisibleProject(projectNo, actorMemberId);
        Important important = importantRepository.getImpProList(actor.getMem_no());
        if (important != null) {
            important.removeImpProject(project);
        }
    }

    private Project requireVisibleProject(Long projectNo, String actorMemberId) {
        Project project = projectRepository.findWithMembersById(projectNo)
                .orElseThrow(() -> new java.util.NoSuchElementException("Not Found Project"));
        if ("y".equalsIgnoreCase(project.getPro_del_chk())
                || (!project.isOwnedBy(actorMemberId) && !project.hasMember(actorMemberId))) {
            throw new java.util.NoSuchElementException("Not Found Project");
        }
        return project;
    }

}
