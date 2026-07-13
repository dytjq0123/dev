package kr.or.dev.service;

import kr.or.dev.dto.project.ProjectUpdateDto;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.mapper.ProjectMapperRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;

    private final ProjectMapperRepository projectMapperRepository;

    private final MemberRepository memberRepository;

    private final KindRepository kindRepository;

    public long insertPro(Project project) {
        Project savePro = projectRepository.save(project);

        savePro.addProjectMember(project.getMember());

        return savePro.getPro_no();
    }

    public void updatePro(ProjectUpdateDto projectUpdateDto, String actorMemberId) {
        Project findPro = requireProjectOwner(projectUpdateDto.getPro_no(), actorMemberId);

        Kind kind = kindRepository.findById(projectUpdateDto.getKind_no()).get();

        findPro.updateProject(projectUpdateDto.getPro_name(), projectUpdateDto.getPro_cont(), kind);
    }

    public void deletePro(Long pro_no, String actorMemberId) {
        Project findPro = requireProjectOwner(pro_no, actorMemberId);
        findPro.deleteProject();
    }

    /**
     * @deprecated Transitional lookup for project-child controllers scheduled for Todo 5/6.
     * Use {@link #getProDetailForMember(Long, String)} from user-facing project routes.
     */
    @Deprecated(since = "Todo 2", forRemoval = false)
    public Project getProDetail(Long pro_no) {
        Project findPro = projectRepository.findById(pro_no).get();

        return findPro;
    }

    @Transactional(readOnly = true)
    public Project getProDetailForMember(Long pro_no, String actorMemberId) {
        return requireVisibleProject(pro_no, actorMemberId);
    }

    @Transactional(readOnly = true)
    public List<Project> getActiveProjectsForMember(String actorMemberId) {
        return projectRepository.findActiveProjectsForMember(actorMemberId);
    }

    public Page<Project> getProPageAllList(Pageable pageable) {
        Page<Project> projectList = projectRepository.findAll(pageable);

        return projectList;
    }

    public int getProkindCnt(Long kind_no) {
        int proKindCnt = projectRepository.findByKindNo(kind_no);

        return proKindCnt;
    }

    public List<Project> getProAllList() {
        List<Project> projectList = projectRepository.findAll();

        return projectList;
    }

    public int getProMonthCnt(String create_date) {
        int proMonthCnt = projectMapperRepository.getProMonthCnt(create_date);

        return proMonthCnt;
    }

    public List<Project> getMyProList(Long mem_no) {
        Member member = memberRepository.findById(mem_no).get();
        member.getProjectList().forEach(project -> {
            member.setProject(project);
        });

        return member.getProjectList();
    }

    public void updateColor(Long pro_no, String pro_color, String actorMemberId) {
        Project project = requireProjectOwner(pro_no, actorMemberId);
        project.updateColor(pro_color);
    }

    public void addProjectMember(Long pro_no, List<String> mem_idList, String actorMemberId) {
        Project project = requireProjectOwner(pro_no, actorMemberId);
        for (String mem_id : mem_idList) {
            Member member = memberRepository.findByMemId(mem_id).get();
            project.addProjectMember(member);
        }
    }

    public void leaveProject(Long pro_no, String actorMemberId) {
        Project project = requireVisibleProject(pro_no, actorMemberId);

        if (project.isOwnedBy(actorMemberId)) {
            throw new AccessDeniedException("프로젝트 소유자는 프로젝트를 나갈 수 없습니다.");
        }

        Member participant = project.getMemberList().stream()
                .filter(member -> member.getMem_id().equals(actorMemberId))
                .findFirst()
                .orElseThrow(this::projectNotFound);
        project.remProjectMember(participant);
    }

    private Project requireVisibleProject(Long proNo, String actorMemberId) {
        Project project = projectRepository.findWithMembersById(proNo)
                .orElseThrow(this::projectNotFound);

        if (!project.isOwnedBy(actorMemberId) && !project.hasMember(actorMemberId)) {
            throw projectNotFound();
        }

        return project;
    }

    private Project requireProjectOwner(Long proNo, String actorMemberId) {
        Project project = requireVisibleProject(proNo, actorMemberId);

        if (!project.isOwnedBy(actorMemberId)) {
            throw new AccessDeniedException("프로젝트 소유자만 이 작업을 수행할 수 있습니다.");
        }

        return project;
    }

    private NoSuchElementException projectNotFound() {
        return new NoSuchElementException("Not Found Project");
    }

}
