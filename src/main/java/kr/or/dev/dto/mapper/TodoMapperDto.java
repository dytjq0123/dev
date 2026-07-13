package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class TodoMapperDto {

    private Long todo_no;				// 할일번호
    private String todo_title;			// 제목
    private LocalDateTime todo_time;				// 작성일시
    private int todo_rate;				// 진행률
    private String todo_del_chk;		// 삭제여부
    private String todo_fix_chk;		// 고정유무
    private LocalDateTime todo_fix_date;			// 고정일
    private Long pro_no;					// 프로젝트 번호
    private String mem_id;				// 작성자ID
    private String mem_nick;			// 작성자Nick
    private int coll_chk;				// 담아두기 유무
    private String pro_name;		// 프로젝트명
}
