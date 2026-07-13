package kr.or.dev.repository;

import kr.or.dev.entity.timeline.vote.Vote;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VoteRepository extends JpaRepository<Vote, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vote v where v.vote_no = :voteNo")
    Optional<Vote> findByIdForUpdate(@Param("voteNo") Long voteNo);
}
