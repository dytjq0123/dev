package kr.or.dev.repository;

import kr.or.dev.entity.timeline.task.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    @EntityGraph(attributePaths = {"project", "member", "memberList"})
    @Query("select distinct t from Task t left join t.project.memberList pm "
            + "where t.task_del_chk = 'n' and t.project.pro_del_chk = 'n' "
            + "and (t.project.member.mem_id = :memberId or pm.mem_id = :memberId)")
    List<Task> findVisibleForMember(@Param("memberId") String memberId);

    @EntityGraph(attributePaths = {"project", "member", "memberList"})
    @Query("select distinct t from Task t where t.project.pro_no = :projectNo "
            + "and t.task_del_chk = 'n' and t.project.pro_del_chk = 'n'")
    List<Task> findVisibleByProjectId(@Param("projectNo") Long projectNo);
}
