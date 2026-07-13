package kr.or.dev.repository;

import kr.or.dev.entity.board.post_reply.PostReply;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PostReplyRepository extends JpaRepository<PostReply, Long> {

//    @EntityGraph(attributePaths = {"member"})
//    List<PostReply> findByPostNo(@Param("post_no") Long post_no);
}
