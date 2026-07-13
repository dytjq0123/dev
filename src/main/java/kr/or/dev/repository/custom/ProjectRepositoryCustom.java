package kr.or.dev.repository.custom;

import kr.or.dev.dto.mapper.ProjectMapperDto;

import java.util.List;
import java.util.Map;

public interface ProjectRepositoryCustom {

    // 프로젝트 검색 조회
    List<ProjectMapperDto> getProSearchList(Map paramMap);

    // 월별 프로젝트 갯수 조회
    int getProMonthCnt(String pro_date);
}
