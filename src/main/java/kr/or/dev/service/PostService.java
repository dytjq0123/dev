package kr.or.dev.service;

import kr.or.dev.dto.post.PostUpdateDto;
import kr.or.dev.entity.board.post.Post;
import kr.or.dev.repository.PostRepository;
import org.apache.ibatis.javassist.NotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@Transactional
public class PostService {

    @Autowired
    private PostRepository postRepository;

    // 게시글 리스트 반환
    public Page<Post> getPostPageList(String post_kind, Pageable pageable) {
        Page<Post> postList = postRepository.getPostList(post_kind, pageable);

        return postList;
    }

    // 게시글 생성
    public int insertPost(Post post) {
        Post savePost = postRepository.save(post);

        if(savePost != null) {
            return 1;
        }else {
            return 0;
        }
    }

    // 게시글 수정
    public void updatePost(PostUpdateDto postUpdateDto) throws NotFoundException {
        Post findPost = postRepository.findById(postUpdateDto.getPost_no()).orElseThrow(() -> new NotFoundException("Not Found Post"));
        findPost.updatePost(postUpdateDto.getPost_title(),
                postUpdateDto.getPost_cont(),
                postUpdateDto.getPost_pw_chk(),
                postUpdateDto.getPost_pw());
    }

    // 게시글 삭제 처리
    public void deletePost(Long post_no) throws NotFoundException {
        Post findPost = postRepository.findById(post_no).orElseThrow(() -> new NotFoundException("Not Found Post"));
        findPost.deletePost();
    }






}
