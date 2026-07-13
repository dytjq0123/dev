package kr.or.dev.repository;

import kr.or.dev.entity.board.post.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    @Query("select p from Post p where p.post_kind = :post_kind and p.post_del_chk = 'n'")
    Page<Post> getPostList(@Param("post_kind") String post_kind, Pageable pageable);
}
