package kr.or.dev.dto.post;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PostUpdateDto {

    private Long post_no;
    private String post_title;
    private String post_cont;
    private String post_pw_chk;
    private String post_pw;
}
