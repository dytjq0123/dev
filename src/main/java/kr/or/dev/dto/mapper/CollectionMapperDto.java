package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class CollectionMapperDto {

    private Long coll_no;		// 담아둔글번호
    private LocalDateTime create_date;		// 등록일
    private String mem_id;		// 회원ID
    private Long schd_no;		// 일정글번호
    private Long vote_no;		// 투표글번호
    private Long todo_no;		// 할일번호
    private Long basic_no;		// 일반글번호
    private Long task_no;		// 업무글번호
}
