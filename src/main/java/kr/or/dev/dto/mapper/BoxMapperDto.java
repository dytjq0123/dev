package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class BoxMapperDto {

    private Long box_no;			// 보관함번호
    private String box_name;	// 보관함명
    private int box_index;		// 조회순번
    private String box_del_chk;	// 삭제여부
    private LocalDateTime create_date;		// 등록일
    private String mem_id;		// 회원ID
    private int pro_box_chk;	// 해당 프로젝트의 보관함 유무
}
