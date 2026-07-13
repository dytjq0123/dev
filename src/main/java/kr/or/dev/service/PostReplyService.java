package kr.or.dev.service;

import kr.or.dev.dto.postRep.PostReplyUpdateDto;
import kr.or.dev.entity.board.post.Post;
import kr.or.dev.entity.board.post_reply.PostReply;
import kr.or.dev.repository.PostReplyRepository;
import kr.or.dev.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.javassist.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class PostReplyService {

    private final PostReplyRepository postReplyRepository;

    private final PostRepository postRepository;


    // 게시판의 댓글 리스트
    public List<PostReply> getPostReplyList(Long post_no) {
        Post post = postRepository.findById(post_no).get();

//        List<PostReply> postReplyList = postReplyRepository.findByPostNo(post_no);

        return post.getReplyList();
    }

    // 게시판의 댓글 생성
    public int insertPostRep(PostReply postReply) {
        PostReply savePostRep = postReplyRepository.save(postReply);

        if(savePostRep != null){
            return 1;
        }else {
            return 0;
        }
    }

    // 게시판의 댓글 수정
    public void updatePostRep(PostReplyUpdateDto postReplyUpdateDto) throws NotFoundException {
        PostReply findPostRep = postReplyRepository.findById(postReplyUpdateDto.getPost_rep_no()).orElseThrow(() -> new NotFoundException("Not Fount PostReply"));
        findPostRep.updatePostReply(postReplyUpdateDto.getPost_rep_cont());
    }

    // 게시판의 댓글 삭제 처리
    public void deletePostRep(Long post_rep_no) throws NotFoundException {
        PostReply findPostRep = postReplyRepository.findById(post_rep_no).orElseThrow(() -> new NotFoundException("Not Found PostRep"));
        findPostRep.deletePostReply();
    }





}
