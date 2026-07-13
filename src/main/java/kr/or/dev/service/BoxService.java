package kr.or.dev.service;

import kr.or.dev.dto.box.BoxUpdateDto;
import kr.or.dev.dto.box.BoxProjectListDto;
import kr.or.dev.entity.group.box.Box;
import kr.or.dev.entity.group.important.Important;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.repository.BoxRepository;
import kr.or.dev.repository.ImportantRepository;
import kr.or.dev.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class BoxService {

    private final BoxRepository boxRepository;

    private final ProjectService projectService;

    private final ImportantRepository importantRepository;

    private final ProjectRepository projectRepository;

    public long insertBox(Box box) {
        Box saveBox = boxRepository.save(box);

        return saveBox.getBox_no();
    }

    public void updateBox(BoxUpdateDto boxUpdateDto, String actorMemberId) {
        Box findBox = requireOwnedBox(boxUpdateDto.getBox_no(), actorMemberId);
        findBox.updateBox(boxUpdateDto.getBox_name());

    }

    public void deleteBox(Long box_no, String actorMemberId) {
        Box box = requireOwnedBox(box_no, actorMemberId);
        box.deleteBox();
        boxRepository.delete(box);
    }

    @Transactional(readOnly = true)
    public BoxProjectListDto getBoxDetail(Long box_no, String actorMemberId) {
        Box box = requireOwnedBox(box_no, actorMemberId);
        List<Project> visibleProjects = projectRepository.findActiveBoxProjectsForMember(box_no, actorMemberId);
        Important important = importantRepository.findWithProjectListByMemberId(actorMemberId).orElse(null);
        if (important != null) {
            visibleProjects.forEach(project -> {
                if (important.getProjectList().contains(project)) {
                    project.setImp_chk();
                }
            });
        }
        return new BoxProjectListDto(box.getBox_name(), visibleProjects);
    }

    public void addProject(Long box_no, Long pro_no, String actorMemberId) {
        Box box = requireOwnedBox(box_no, actorMemberId);
        Project project = projectService.getProDetailForMember(pro_no, actorMemberId);
        box.addBoxProject(project);
    }

    public void delProject(Long box_no, Long pro_no, String actorMemberId) {
        Box box = boxRepository.findOwnedBoxWithProjects(box_no, actorMemberId)
                .orElseThrow(() -> new NoSuchElementException("Not Found Box"));
        if (!box.removeBoxProject(pro_no)) {
            throw new NoSuchElementException("Not Found Box Project");
        }
    }

    @Transactional(readOnly = true)
    public List<Long> getBoxNosContainingProject(String actorMemberId, Long projectNo) {
        return boxRepository.findBoxNosContainingProject(actorMemberId, projectNo);
    }

    private Box requireOwnedBox(Long boxNo, String actorMemberId) {
        return boxRepository.findOwnedBox(boxNo, actorMemberId)
                .orElseThrow(() -> new NoSuchElementException("Not Found Box"));
    }

}
