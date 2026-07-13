package kr.or.dev.dto.timeline.schedule;

import kr.or.dev.entity.timeline.schedule.Schedule;

public record CalendarScheduleDto(
        Long schd_no,
        String schd_title,
        String schd_loc,
        String schd_memo,
        String schd_alarm,
        String schd_start_time,
        String schd_end_time,
        String mem_nick,
        Long pro_no
) {
    public static CalendarScheduleDto from(Schedule schedule) {
        return new CalendarScheduleDto(
                schedule.getSchd_no(),
                schedule.getSchd_title(),
                schedule.getSchd_loc(),
                schedule.getSchd_memo(),
                schedule.getSchd_alarm(),
                schedule.getSchd_start_time(),
                schedule.getSchd_end_time(),
                schedule.getMember().getMem_nick(),
                schedule.getProject().getPro_no()
        );
    }
}
