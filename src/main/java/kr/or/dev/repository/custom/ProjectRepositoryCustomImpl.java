package kr.or.dev.repository.custom;

import kr.or.dev.dto.mapper.ProjectMapperDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class ProjectRepositoryCustomImpl implements ProjectRepositoryCustom{

    @Override
    public List<ProjectMapperDto> getProSearchList(Map paramMap) {
        return null;
    }

    @Override
    public int getProMonthCnt(String pro_date) {
        return 0;
    }
}
