package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PickMapperDto {

    private Long pick_no;		// 지정한글번호
    private String mem_id;		// 지정된회원
    private Long schd_no;		// 일정글번호
    private Long vote_no;		// 투표글번호
    private Long todo_no;		// 할일번호
    private Long basic_no;		// 일반글번호
    private Long task_no;		// 업무글번호
}
