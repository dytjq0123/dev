package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class PostReplyMapperDto {

    private Long post_rep_no;			// 게시글댓글번호
    private String post_rep_cont;		// 내용
    private String post_rep_del_chk;	// 삭제여부
    private LocalDateTime post_rep_date;			// 작성일
    private int post_no;				// 게시글번호
    private String mem_id;				// 작성자ID
    private String mem_nick;			// 작성자Nick
}
