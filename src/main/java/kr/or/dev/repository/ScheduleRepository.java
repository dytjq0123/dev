package kr.or.dev.repository;

import kr.or.dev.entity.timeline.schedule.Schedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScheduleRepository extends JpaRepository<Schedule, Long> {

    @Query("select distinct s from Schedule s join fetch s.member m join fetch s.project p " +
            "left join p.memberList participant " +
            "where m.mem_id = :memberId and (p.member.mem_id = :memberId or participant.mem_id = :memberId) " +
            "and s.schd_del_chk = 'n' and p.pro_del_chk = 'n'")
    List<Schedule> findActiveCalendarByMemberId(@Param("memberId") String memberId);

    @Query("select s from Schedule s join fetch s.member m join fetch s.project p " +
            "where p.pro_no = :projectNo and m.mem_id = :memberId " +
            "and s.schd_del_chk = 'n' and p.pro_del_chk = 'n'")
    List<Schedule> findActiveCalendarByProjectAndMemberId(@Param("projectNo") Long projectNo,
                                                           @Param("memberId") String memberId);

    @Query("select distinct s from Schedule s join fetch s.member m join fetch s.project p " +
            "left join p.memberList participant " +
            "where m.mem_id = :memberId and (p.member.mem_id = :memberId or participant.mem_id = :memberId) " +
            "and s.schd_alarm = :alarm " +
            "and s.schd_del_chk = 'n' and p.pro_del_chk = 'n'")
    List<Schedule> findActiveNotifications(@Param("memberId") String memberId,
                                           @Param("alarm") String alarm);

}
