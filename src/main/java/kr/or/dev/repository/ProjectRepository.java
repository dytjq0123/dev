package kr.or.dev.repository;

import kr.or.dev.entity.group.project.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    Page<Project> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"kind"})
    @Query("select count(p) from Project p")
    int findByKindNo(@Param("kind_no") Long kind_no);

    @EntityGraph(attributePaths = {"member", "memberList"})
    @Query("select distinct p from Project p where p.pro_no = :proNo and p.pro_del_chk = 'n'")
    Optional<Project> findWithMembersById(@Param("proNo") Long proNo);

    @EntityGraph(attributePaths = {"member", "memberList"})
    @Query("select distinct p from Project p left join p.memberList member "
            + "where p.pro_del_chk = 'n' and (p.member.mem_id = :memberId or member.mem_id = :memberId)")
    List<Project> findActiveProjectsForMember(@Param("memberId") String memberId);

    @Query("select (count(p) > 0) from Project p "
            + "left join p.memberList firstMember "
            + "left join p.memberList secondMember "
            + "where p.pro_del_chk = 'n' "
            + "and (p.member.mem_id = :firstMemberId or firstMember.mem_id = :firstMemberId) "
            + "and (p.member.mem_id = :secondMemberId or secondMember.mem_id = :secondMemberId)")
    boolean existsActiveSharedProject(
            @Param("firstMemberId") String firstMemberId,
            @Param("secondMemberId") String secondMemberId
    );

    @EntityGraph(attributePaths = {"member", "memberList"})
    @Query("select distinct p from Project p join p.boxList box left join p.memberList projectMember "
            + "where box.box_no = :boxNo and p.pro_del_chk = 'n' "
            + "and (p.member.mem_id = :memberId or projectMember.mem_id = :memberId)")
    List<Project> findActiveBoxProjectsForMember(
            @Param("boxNo") Long boxNo,
            @Param("memberId") String memberId
    );
}
