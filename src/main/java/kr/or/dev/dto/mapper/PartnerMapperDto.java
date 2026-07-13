package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class PartnerMapperDto {

    private Long ptn_no;					// 동료신청번호
    private LocalDateTime ptn_apply_date;		// 신청일
    private LocalDateTime ptn_accept_date;		// 수락일
    private String ptn_chk;				// 수락여부
    private String ptn_apply;			// 신청자ID
    private String ptn_accept;			// 수락자ID
    private String ptn_apply_nick;		// 신청자Nick
    private String ptn_accept_nick;		// 수락자Nick

    private String mem_id;			// 이메일
    private String mem_nick;		// 닉네임
}
