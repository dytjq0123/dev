package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TaskUserMapperDto {

    private Long task_user_no;		// 업무담당자번호
    private Long task_no;			// 업무글번호
    private String tu_mem_id;		// 업무지정자id
    private String mem_nick;		// 작성자Nick(vo에서만 사용)
}
