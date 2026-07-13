package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TodoItemMapperDto {

    private Long ti_no;			// 할일항목번호
    private String ti_cont;		// 할일내용
    private String ti_date;		// 할일일자
    private String ti_chk;		// 완료유무
    private Long todo_no;		// 할일번호
    private String ti_mem_id;	// 지정담당자ID
    private String mem_nick;	// 작성자Nick
}
