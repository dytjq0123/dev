package kr.or.dev.repository.mapper;

import kr.or.dev.dto.mapper.ProjectMapperDto;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ImportantMapperRepository {

    // 중요 프로젝트 정보 조회
    List<ProjectMapperDto> getImpProList(String mem_id);
}
