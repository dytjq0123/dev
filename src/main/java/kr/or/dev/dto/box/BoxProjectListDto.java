package kr.or.dev.dto.box;

import kr.or.dev.entity.group.project.Project;

import java.util.List;

public record BoxProjectListDto(String boxName, List<Project> projects) {
}
