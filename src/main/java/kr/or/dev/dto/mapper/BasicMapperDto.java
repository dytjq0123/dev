package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class BasicMapperDto {

    private Long basic_no;			// 일반글번호
    private String basic_cont;		// 내용
    private LocalDateTime create_date;		// 작성일시
    private String basic_del_chk;	// 삭제여부
    private String basic_fix_chk;	// 고정유무
    private LocalDateTime basic_fix_date;	// 고정일
    private Long pro_no;				// 프로젝트번호
    private String mem_id;			// 작성자ID
    private int coll_chk;			// 담아두기 유무
    private String mem_nick;		// 작성자Nick
    private String pro_name;		// 프로젝트명
}
