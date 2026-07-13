package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class VoteItemUserMapperDto {

    private Long vi_no;			// 투표항목번호 (pk)
    private String mem_id;		// 투표자ID (pk)
    private LocalDateTime viu_date;		// 투표일
}
