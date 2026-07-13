package kr.or.dev.service;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.timeline.vote.VoteUpdateDto;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.vote.Vote;
import kr.or.dev.entity.timeline.vote_item.VoteItem;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.VoteItemRepository;
import kr.or.dev.repository.VoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
@RequiredArgsConstructor
public class VoteService {

    private final VoteRepository voteRepository;

    private final ProjectRepository projectRepository;

    private final MemberRepository memberRepository;

    private final VoteItemRepository voteItemRepository;

    public long insertVote(Long pro_no,
                          String vote_title,
                          List<String> vi_contList,
                          String vote_end_time,
                          UserDetailsImpl userDetails) {

        Member member = memberRepository.findByMemId(userDetails.getMember().getMem_id())
                .orElseThrow(this::memberNotFound);
        Project project = requireVisibleProject(pro_no, member.getMem_id());

        Vote saveVote = voteRepository.save(Vote.builder()
                .vote_title(vote_title)
                .member(member)
                .project(project)
                .vote_end_time(vote_end_time)
                .build());

        if(vi_contList != null){
            for(int i = 0; i < vi_contList.size(); i++){
                VoteItem saveVoteItem = voteItemRepository.save(VoteItem.builder()
                        .vi_cont(vi_contList.get(i))
                        .vote(saveVote)
                        .build());
                saveVote.addVoteItem(saveVoteItem);
            }
        }

        return saveVote.getVote_no();
    }

    public void updateVote(VoteUpdateDto voteUpdateDto, String actorMemberId) {
        Vote findVote = requireVoteAuthor(voteUpdateDto.getVote_no(), actorMemberId);

        for (VoteItem voteItem : new ArrayList<>(findVote.getVoteItemList())) {
            findVote.remVoteItem(voteItem);
            voteItemRepository.delete(voteItem);
        }

        if(voteUpdateDto.getVi_contList().size() > 0){
            for(int i = 0; i < voteUpdateDto.getVi_contList().size(); i++){
                if(findVote.getVoteItemList().size() < 6){
                    VoteItem saveVoteItem = voteItemRepository.save(VoteItem.builder()
                            .vi_cont(voteUpdateDto.getVi_contList().get(i))
                            .vote(findVote)
                            .build());
                    if(findVote.getVoteItemList().size() < 6){
                        findVote.addVoteItem(saveVoteItem);
                    }
                }
            }
        }
        findVote.updateVote(voteUpdateDto.getVote_title(), voteUpdateDto.getVote_end_time());
    }

    public void deleteVote(Long vote_no, String actorMemberId) {
        Vote vote = requireVoteAuthor(vote_no, actorMemberId);
        vote.deleteVote();
    }

    public void fixChkVote(Long vote_no, String vote_fix_chk, String actorMemberId) {
        Vote vote = requireActiveVote(vote_no);
        Project project = requireVisibleProject(vote.getProject().getPro_no(), actorMemberId);
        if (!project.isOwnedBy(actorMemberId)) {
            throw new AccessDeniedException("프로젝트 소유자만 투표를 고정할 수 있습니다.");
        }
        vote.fixChkVote(vote_fix_chk);
    }

    @Transactional(readOnly = true)
    public Vote getVoteDetailForMember(Long voteNo, String actorMemberId) {
        Vote vote = requireActiveVote(voteNo);
        requireVisibleProject(vote.getProject().getPro_no(), actorMemberId);
        return vote;
    }

    public List<TimeLine> getVoteProList(Long pro_no, Member member) {
        List<TimeLine> resultList = new ArrayList<>();

        Project project = projectRepository.findById(pro_no).get();

        project.getVoteList().forEach(vote -> {
            if(vote.getVote_del_chk().equals("n")){
                TimeLine newTl = new TimeLine();
                newTl.setVote(vote);
                newTl.setMember(vote.getMember());
                newTl.setFix_chk(vote.getVote_fix_chk());

                vote.getReplyList().forEach(reply -> {
                    if(reply.getRep_del_chk().equals("n")){
                        newTl.addReplyList(reply);
                    }
                });
                newTl.setTime(vote.getCreateDate());
                if(member.getCollection() != null){
                    if(member.getCollection().getVoteList().contains(vote)){
                        newTl.setColl_chk(1);
                    }
                }
                resultList.add(newTl);
            }
        });

        return resultList;
    }

//    public List<TimeLine> getVoteCollList(Long mem_no) {
//        Member member = memberRepository.findById(mem_no).get();
//
//        List<TimeLine> resultList = new ArrayList<>();
//
//        member.getCollectionList().forEach(collection -> {
//            TimeLine newTl = new TimeLine();
//            newTl.setVote(collection.getVote());
//            newTl.setMember(collection.getVote().getMember());
//            newTl.setFix_chk(collection.getVote().getVote_fix_chk());
//            newTl.setReplyList(collection.getVote().getReplyList());
//            resultList.add(newTl);
//        });
//
//        return resultList;
//
//    }

    public void voting(Long vote_no,
                       Long vi_no,
                       UserDetailsImpl userDetails) {

        Member member = memberRepository.findByMemId(userDetails.getMember().getMem_id())
                .orElseThrow(this::memberNotFound);
        Vote vote = voteRepository.findByIdForUpdate(vote_no).orElseThrow(this::voteNotFound);
        if ("y".equalsIgnoreCase(vote.getVote_del_chk())) {
            throw voteNotFound();
        }
        requireVisibleProject(vote.getProject().getPro_no(), member.getMem_id());
        VoteItem voteItem = voteItemRepository.findById(vi_no).orElseThrow(this::voteItemNotFound);
        if (!voteItem.getVote().getVote_no().equals(vote.getVote_no())) {
            throw new IllegalArgumentException("투표 항목이 해당 투표에 속하지 않습니다.");
        }
        VoteItem existingSelection = vote.getVoteItemList().stream()
                .filter(item -> item.getMemberList().contains(member))
                .findFirst()
                .orElse(null);
        if (existingSelection != null && !existingSelection.getVi_no().equals(vi_no)) {
            throw new IllegalArgumentException("하나의 투표에서는 한 항목만 선택할 수 있습니다.");
        }
        if (!vote.getMemberList().contains(member)) {
            vote.addVoteMember(member);
        }
        if (!voteItem.getMemberList().contains(member)) {
            voteItem.addVoteItemMember(member);
        }

    }

    public long resetVote(Long vote_no, UserDetailsImpl userDetails) {
        Member member = memberRepository.findByMemId(userDetails.getMember().getMem_id())
                .orElseThrow(this::memberNotFound);
        Vote vote = requireActiveVote(vote_no);
        requireVisibleProject(vote.getProject().getPro_no(), member.getMem_id());

        vote.remVoteMember(member);

        vote.getVoteItemList().forEach(voteItem -> {
            if(voteItem.getMemberList().contains(member)){
                voteItem.getMemberList().remove(member);
            }
        });

        return vote.getVote_no();
    }

    private Vote requireVoteAuthor(Long voteNo, String actorMemberId) {
        Vote vote = requireActiveVote(voteNo);
        requireVisibleProject(vote.getProject().getPro_no(), actorMemberId);
        if (!vote.getMember().getMem_id().equals(actorMemberId)) {
            throw new AccessDeniedException("투표 작성자만 이 작업을 수행할 수 있습니다.");
        }
        return vote;
    }

    private Vote requireActiveVote(Long voteNo) {
        Vote vote = voteRepository.findById(voteNo).orElseThrow(this::voteNotFound);
        if ("y".equalsIgnoreCase(vote.getVote_del_chk())) {
            throw voteNotFound();
        }
        return vote;
    }

    private Project requireVisibleProject(Long projectNo, String actorMemberId) {
        Project project = projectRepository.findWithMembersById(projectNo).orElseThrow(this::projectNotFound);
        if ("y".equalsIgnoreCase(project.getPro_del_chk())
                || (!project.isOwnedBy(actorMemberId) && !project.hasMember(actorMemberId))) {
            throw projectNotFound();
        }
        return project;
    }

    private NoSuchElementException projectNotFound() {
        return new NoSuchElementException("Not Found Project");
    }

    private NoSuchElementException voteNotFound() {
        return new NoSuchElementException("Not Found Vote");
    }

    private NoSuchElementException voteItemNotFound() {
        return new NoSuchElementException("Not Found Vote Item");
    }

    private NoSuchElementException memberNotFound() {
        return new NoSuchElementException("Not Found Member");
    }



}
