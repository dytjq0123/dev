package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VoteItemMapperDto {

    private Long vi_no;			// 투표항목번호 (pk)
    private String vi_cont;		// 투표항목내용
    private String vi_del_chk;	// 삭제여부
    private Long vote_no;		// 투표글번호
    private int viu_cnt;		// 투표한 회원 수
    private int viu_chk;		// 투표 유무 체크
}
