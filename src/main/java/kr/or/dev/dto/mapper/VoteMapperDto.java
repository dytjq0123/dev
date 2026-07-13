package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class VoteMapperDto {

    private Long vote_no;			// 투표글번호(pk)
    private String vote_title;		// 제목
    private LocalDateTime vote_time;			// 작성일시
    private String vote_del_chk;	// 삭제여부
    private String vote_fix_chk;	// 고정유무
    private LocalDateTime vote_fix_date;		// 고정일
    private Long pro_no;				// 프로젝트번호
    private String mem_id;			// 작성자ID
    private String vote_end_time;	// 투표종료일
    private String mem_nick;		// 작성자Nick
    private int coll_chk;			// 담아두기 유무
    private String pro_name;		// 프로젝트명

}
