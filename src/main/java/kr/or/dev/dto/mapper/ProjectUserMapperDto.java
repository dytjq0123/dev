package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ProjectUserMapperDto {

    private Long pro_no;					// 프로젝트번호(pk)
    private String mem_id;				// 참여자ID(pk)
    private String pro_user_man_chk;	// 관리자유무
    private LocalDateTime pro_user_date;			// 참여일
    private String mem_nick;			// 작성자Nick
    private String pro_user_color;		// 프로젝트색상
}
