package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class MemberMapperDto {

    private String mem_id;			// 이메일
    private String mem_name;		// 이름
    private String mem_nick;		// 닉네임
    private String mem_pw;			// 비밀번호
    private LocalDateTime mem_date;			// 가입일
    private String mem_chk;			// 활성화유무
    private String mem_alim_kind;	// 알림구분
    private String mem_pic_name;	// 프로필사진명
    private String mem_pic_path;	// 프로필사진경로
    private String mem_pic_upload;	// 프로필업로드명
    private String mem_phone;		// 핸드폰번호
    private String mem_howjoin;		// 가입방법
}
