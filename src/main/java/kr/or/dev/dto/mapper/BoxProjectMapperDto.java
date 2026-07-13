package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class BoxProjectMapperDto {

    private Long pro_no;			// 프로젝트번호
    private Long box_no;			// 보관함번호
    private LocalDateTime box_pro_date;	// 등록일
}
