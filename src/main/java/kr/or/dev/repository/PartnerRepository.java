package kr.or.dev.repository;

import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.partner.Partner;
import kr.or.dev.dto.chat.ChatMemberDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PartnerRepository extends JpaRepository<Partner, Long> {
    @Query("select p from Partner p where p.ptn_chk = 'y' and (p.ptn_apply = :member or p.ptn_accept = :member)")
    List<Partner> getPtnMyList(@Param("member") Member member);

    @Query("select (count(p) > 0) from Partner p "
            + "where p.ptn_chk = 'y' and "
            + "((p.ptn_apply.mem_id = :firstMemberId and p.ptn_accept.mem_id = :secondMemberId) "
            + "or (p.ptn_apply.mem_id = :secondMemberId and p.ptn_accept.mem_id = :firstMemberId))")
    boolean existsAcceptedRelationship(
            @Param("firstMemberId") String firstMemberId,
            @Param("secondMemberId") String secondMemberId
    );

    @Query("select new kr.or.dev.dto.chat.ChatMemberDto("
            + "case when p.ptn_apply.mem_id = :memberId then p.ptn_accept.mem_id else p.ptn_apply.mem_id end, "
            + "case when p.ptn_apply.mem_id = :memberId then p.ptn_accept.mem_nick else p.ptn_apply.mem_nick end) "
            + "from Partner p where p.ptn_chk = 'y' "
            + "and (p.ptn_apply.mem_id = :memberId or p.ptn_accept.mem_id = :memberId)")
    List<ChatMemberDto> findAcceptedRecipients(@Param("memberId") String memberId);

    @Query("select p from Partner p join fetch p.ptn_apply join fetch p.ptn_accept "
            + "where p.ptn_chk = 'y' and (p.ptn_apply.mem_id = :memberId or p.ptn_accept.mem_id = :memberId)")
    List<Partner> findAcceptedPartnersForNavigation(@Param("memberId") String memberId);

//    @Query("select p from Partner p where p.ptn_chk = 'y' and p.ptn_apply = :member")
//    List<Partner> getPtnMyListApply(@Param("member") Member member);

//    @Query("select p from Partner p where p.ptn_chk = 'y' and p.ptn_accept = :member")
//    List<Partner> getPtnMyListAccept(@Param("member") Member member);

    @Query("select count(p) from Partner p")
    int getPtnSeq();
}
