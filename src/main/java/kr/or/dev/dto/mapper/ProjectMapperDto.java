package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ProjectMapperDto {

    private Long pro_no;				// 프로젝트번호
    private String pro_name;		// 프로젝트명
    private String pro_cont;		// 프로젝트설명
    private String pro_del_chk;		// 삭제여부
    private LocalDateTime pro_date;			// 등록일
    private Long kind_no;			// 분류코드
    private String mem_id;			// 개설자ID
    private String kind_name;		// 분류명
    private String pro_user_color;	// 프로젝트 색상
    private int imp_chk;			// 중요프로젝트 체크
    private String mem_nick;		// 개설자 닉네임
    private int rn;					// 순서
}
