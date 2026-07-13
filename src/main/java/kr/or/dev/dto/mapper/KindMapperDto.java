package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class KindMapperDto {

    private Long kind_no;			// 분류코드
    private String kind_name;		// 분류명
    private LocalDateTime kind_date;			// 등록일
    private String kind_del_chk;	// 삭제여부
}
