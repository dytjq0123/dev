package kr.or.dev.entity.board.post_reply;

import kr.or.dev.entity.BaseTimeEntity;
import kr.or.dev.entity.board.post.Post;
import kr.or.dev.entity.member.Member;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import jakarta.persistence.*;

@Entity
@Getter
@NoArgsConstructor
public class PostReply extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long post_rep_no;			    // 게시글댓글번호
    private String post_rep_cont;		    // 내용
    private String post_rep_del_chk;	    // 삭제여부

    @JoinColumn(name = "post_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Post post;				        // 게시글

    @JoinColumn(name = "mem_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Member member;				    // 작성자

    @Builder
    public PostReply(String post_rep_cont, Post post, Member member) {
        this.post_rep_cont = post_rep_cont;
        this.post_rep_del_chk = "n";
        this.post = post;
        this.member = member;
    }

    public void updatePostReply(String post_rep_cont) {
        this.post_rep_cont = post_rep_cont;
    }

    public void deletePostReply() {
        this.post_rep_del_chk = "y";
    }
}
