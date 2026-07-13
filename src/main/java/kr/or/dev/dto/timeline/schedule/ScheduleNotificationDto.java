package kr.or.dev.dto.timeline.schedule;

import kr.or.dev.entity.timeline.schedule.Schedule;

public record ScheduleNotificationDto(
        Long schd_no,
        String schd_title,
        String schd_start_time,
        Long pro_no
) {
    public static ScheduleNotificationDto from(Schedule schedule) {
        return new ScheduleNotificationDto(
                schedule.getSchd_no(),
                schedule.getSchd_title(),
                schedule.getSchd_start_time(),
                schedule.getProject().getPro_no()
        );
    }
}
