package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class TaskMapperDto {

    private Long task_no;				// 업무글번호
    private String task_title;			// 제목
    private String task_state;			// 업무상태
    private String task_cont;			// 내용
    private String task_start_date;		// 시작일
    private String task_end_date;		// 종료일
    private int task_rate;				// 진행률
    private String task_priority;		// 우선순위
    private String task_del_chk;		// 삭제여부
    private String task_fix_chk;		// 고정유무
    private LocalDateTime task_fix_date;			// 고정일
    private LocalDateTime task_time;				// 작성일시
    private Long pro_no;					// 프로젝트번호
    private String mem_id;				// 작성자ID
    private String mem_nick;			// 작성자Nick
    private int coll_chk;				// 담아두기 유무
    private String pro_name;			// 프로젝트명
}
