package kr.or.dev.repository;

import kr.or.dev.entity.talk.chat_con.ChatConFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatConFileRepository extends JpaRepository<ChatConFile, Long> {

    @Query("select ccf from ChatConFile ccf "
            + "left join fetch ccf.chatCon cc left join fetch cc.member "
            + "left join fetch ccf.chatFile cf left join fetch cf.member "
            + "where ccf.chat.chat_no = :chatNo order by ccf.time asc")
    List<ChatConFile> findRoomEvents(@Param("chatNo") Long chatNo);
}
