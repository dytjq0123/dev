package kr.or.dev.repository;

import kr.or.dev.entity.group.box.Box;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BoxRepository extends JpaRepository<Box, Long> {

    @Query("select distinct b from Box b where b.box_no = :boxNo and b.member.mem_id = :memberId")
    Optional<Box> findOwnedBox(
            @Param("boxNo") Long boxNo,
            @Param("memberId") String memberId
    );

    @EntityGraph(attributePaths = {"projectList"})
    @Query("select distinct b from Box b where b.box_no = :boxNo and b.member.mem_id = :memberId")
    Optional<Box> findOwnedBoxWithProjects(
            @Param("boxNo") Long boxNo,
            @Param("memberId") String memberId
    );

    @Query("select b from Box b where b.member.mem_id = :memberId "
            + "and (b.box_del_chk is null or b.box_del_chk = 'n') order by b.box_no")
    List<Box> findActiveByMemberId(@Param("memberId") String memberId);

    @Query("select b.box_no from Box b join b.projectList project "
            + "where b.member.mem_id = :memberId and project.pro_no = :projectNo")
    List<Long> findBoxNosContainingProject(
            @Param("memberId") String memberId,
            @Param("projectNo") Long projectNo
    );
}
