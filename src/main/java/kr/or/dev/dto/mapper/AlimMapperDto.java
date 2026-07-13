package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class AlimMapperDto {

    private Long alim_no;		// 알림번호
    private LocalDateTime alim_time;		// 알림일시
    private String alim_chk;	// 확인여부
    private String alim_cont;	// 알림내용
    private Long basic_no;		// 일반글번호
    private Long vote_no;		// 투표글번호
    private Long todo_no;		// 할일번호
    private Long schd_no;		// 일정글번호
    private Long task_no;		// 업무글번호
    private Long pick_no;		// 지정한글번호
    private Long ptn_no;			// 동료신청번호
    private Long pro_no;			// 프로젝트번호
    private String mem_id;		// 회원ID
    private String apply;		// 알림 등록 회원ID
    private String accept_date;	// 친구 신청 수락일
}
