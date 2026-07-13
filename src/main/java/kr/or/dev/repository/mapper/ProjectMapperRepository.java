package kr.or.dev.repository.mapper;

import kr.or.dev.dto.mapper.ProjectMapperDto;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

@Mapper
public interface ProjectMapperRepository {

    // 프로젝트 검색 조회
    // 월별 프로젝트 갯수 조회
    int getProMonthCnt(String pro_date);

}
