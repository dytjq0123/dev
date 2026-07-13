package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ReplyMapperDto {

    private Long rep_no;				// 댓글번호(pk)
    private String rep_cont;		// 댓글내용
    private LocalDateTime rep_time;			// 작성일시
    private String rep_del_chk;		// 삭제여부
    private String mem_id;			// 작성자ID
    private Long schd_no;			// 일정글번호
    private Long vote_no;			// 투표글번호
    private Long todo_no;			// 할일번호
    private Long basic_no;			// 일반글번호
    private Long task_no;			// 업무글번호
    private String mem_nick;		// 작성자Nick(vo에서만 사용)
}
