package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ScheduleMapperDto {

    private Long schd_no;			// 일정글번호
    private String schd_title;		// 제목.
    private String schd_loc;		// 장소.
    private String schd_memo;		// 메모.
    private String schd_alarm;		// 알람.
    private String schd_start_time;	// 시작일시
    private String schd_end_time;	// 종료일시
    private LocalDateTime schd_time;			// 작성일시
    private String schd_del_chk;	// 삭제여부
    private String schd_fix_chk;	// 고정유무
    private LocalDateTime schd_fix_date;		// 고정일
    private Long pro_no;				// 프로젝트번호
    private String mem_id;			// 작성자ID
    private String schd_lat;		// 위도
    private String schd_lon;		// 경도
    private int coll_chk;			// 담아두기 유무
    private String mem_nick;		// 작성자Nick
    private String minute;			// 계산된 알람시간
    private String pro_name;		// 프로젝트명
}
