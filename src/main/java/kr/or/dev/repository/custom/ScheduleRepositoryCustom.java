package kr.or.dev.repository.custom;

import kr.or.dev.entity.timeline.schedule.Schedule;

import java.util.List;
import java.util.Map;

public interface ScheduleRepositoryCustom {

    // 일정 검색 조회
    List<Schedule> getSchdSearchList(Map paramMap);
}
