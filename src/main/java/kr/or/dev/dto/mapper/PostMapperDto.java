package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class PostMapperDto {

    private Long post_no;			// 게시글번호
    private String post_kind;		// 게시판분류 (공지사항,문의게시판)
    private String post_title;		// 제목
    private String post_cont;		// 내용
    private LocalDateTime post_date;			// 작성일
    private String post_pw_chk;		// 비밀글유무
    private String post_pw;			// 비밀번호
    private String post_del_chk;	// 삭제유무
    private String mem_id;			// 작성자ID
    private String mem_nick;		// 작성자Nick
}
