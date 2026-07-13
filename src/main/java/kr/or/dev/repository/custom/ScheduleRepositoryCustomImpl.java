package kr.or.dev.repository.custom;

import kr.or.dev.entity.timeline.schedule.Schedule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class ScheduleRepositoryCustomImpl implements ScheduleRepositoryCustom{



    @Override
    public List<Schedule> getSchdSearchList(Map paramMap) {
        return null;
    }
}
