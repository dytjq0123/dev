package kr.or.dev.entity.board.post;

import kr.or.dev.entity.BaseTimeEntity;
import kr.or.dev.entity.board.post_reply.PostReply;
import kr.or.dev.entity.files.Files;
import kr.or.dev.entity.member.Member;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor
public class Post extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long post_no;			// 게시글번호
    private String post_kind;		// 게시판분류 (공지사항,문의게시판)
    private String post_title;		// 제목
    private String post_cont;		// 내용
    private String post_pw_chk;		// 비밀글유무
    private String post_pw;			// 비밀번호
    private String post_del_chk;	// 삭제유무

    @JoinColumn(name = "mem_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Member member;			// 작성자ID

    @OneToMany(mappedBy = "post")
    private List<PostReply> replyList  = new ArrayList<>();

    @OneToMany(mappedBy = "post")
    private List<Files> filesList = new ArrayList<>();

    @Builder
    public Post(String post_kind, String post_title, String post_cont, String post_pw_chk, String post_pw, Member member) {
        this.post_kind = post_kind;
        this.post_title = post_title;
        this.post_cont = post_cont;
        this.post_pw_chk = post_pw_chk;
        this.post_pw = post_pw;
        this.post_del_chk = "n";
        this.member = member;
    }

    public void updatePost(String post_title, String post_cont, String post_pw_chk, String post_pw) {
        this.post_title = post_title;
        this.post_cont = post_cont;
        this.post_pw_chk = post_pw_chk;
        this.post_pw = post_pw;
    }

    public void deletePost() {
        this.post_del_chk = "y";
    }
}
