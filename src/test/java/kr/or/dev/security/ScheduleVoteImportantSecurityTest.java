package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.important.Important;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.schedule.Schedule;
import kr.or.dev.entity.timeline.vote.Vote;
import kr.or.dev.entity.timeline.vote_item.VoteItem;
import kr.or.dev.repository.ImportantRepository;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.ScheduleRepository;
import kr.or.dev.repository.VoteItemRepository;
import kr.or.dev.repository.VoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ScheduleVoteImportantSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired EntityManager entityManager;
    @Autowired MemberRepository memberRepository;
    @Autowired KindRepository kindRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired ScheduleRepository scheduleRepository;
    @Autowired VoteRepository voteRepository;
    @Autowired VoteItemRepository voteItemRepository;
    @Autowired ImportantRepository importantRepository;

    private Member alice;
    private Member bob;
    private Member mallory;
    private Project project;
    private Project foreignProject;
    private Schedule schedule;
    private Vote vote;
    private VoteItem voteItem;
    private VoteItem foreignVoteItem;

    @BeforeEach
    void setUp() {
        alice = memberRepository.save(member("alice@example.com"));
        bob = memberRepository.save(member("bob@example.com"));
        mallory = memberRepository.save(member("mallory@example.com"));
        Kind kind = kindRepository.save(Kind.builder().kind_name("업무").build());

        project = projectRepository.save(Project.builder()
                .pro_name("Alice project").pro_cont("visible").kind(kind).member(alice).build());
        project.addProjectMember(alice);
        project.addProjectMember(bob);
        foreignProject = projectRepository.save(Project.builder()
                .pro_name("Mallory project").pro_cont("private").kind(kind).member(mallory).build());
        foreignProject.addProjectMember(mallory);

        schedule = scheduleRepository.save(Schedule.builder()
                .schd_title("Alice schedule").schd_start_time("2026-07-12 10:00")
                .schd_end_time("2026-07-12 11:00").schd_alarm("2026-07-12 10:00")
                .project(project).member(alice).build());
        vote = voteRepository.save(Vote.builder()
                .vote_title("Alice vote").vote_end_time("2026-07-20 10:00")
                .project(project).member(alice).build());
        voteItem = voteItemRepository.save(VoteItem.builder().vi_cont("one").vote(vote).build());
        vote.addVoteItem(voteItem);
        Vote foreignVote = voteRepository.save(Vote.builder()
                .vote_title("foreign vote").vote_end_time("2026-07-20 10:00")
                .project(foreignProject).member(mallory).build());
        foreignVoteItem = voteItemRepository.save(VoteItem.builder().vi_cont("foreign").vote(foreignVote).build());
        foreignVote.addVoteItem(foreignVoteItem);
        entityManager.flush();
    }

    @Test
    void outsiderCannotEnumerateProjectCalendarsOrCreateSchedule() throws Exception {
        mockMvc.perform(get("/schd/callSchd").param("pro_no", project.getPro_no().toString())
                        .with(authenticated(mallory)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/schd/callSchd2").param("pro_no", project.getPro_no().toString())
                        .with(authenticated(mallory)).with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/schd/insert").with(authenticated(mallory)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("schd_title", "forged")
                        .param("alert_time", "0")
                        .param("datetime", "2026-07-12 10:00   -   2026-07-12 11:00"))
                .andExpect(status().isNotFound());

        assertThat(scheduleRepository.findAll()).extracting(Schedule::getSchd_title)
                .doesNotContain("forged");
    }

    @Test
    void onlyScheduleAuthorCanUpdateOrDeleteAndOnlyOwnerCanFix() throws Exception {
        mockMvc.perform(post("/schd/update").with(authenticated(bob)).with(csrf())
                        .param("schd_no", schedule.getSchd_no().toString())
                        .param("pro_no", project.getPro_no().toString())
                        .param("schd_title", "forged")
                        .param("alert_time", "0")
                        .param("datetime", "2026-07-12 10:00   -   2026-07-12 11:00")
                        .param("defaultDate", "2026-07-12 10:00   -   2026-07-12 11:00"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/schd/delete").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", schedule.getSchd_no().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/schd/fix").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", schedule.getSchd_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isForbidden());

        entityManager.flush();
        entityManager.refresh(schedule);
        assertThat(schedule.getSchd_title()).isEqualTo("Alice schedule");
        assertThat(schedule.getSchd_del_chk()).isEqualTo("n");
        assertThat(schedule.getSchd_fix_chk()).isEqualTo("n");
    }

    @Test
    void scheduleMutationRejectsFormerGetAndMissingCsrf() throws Exception {
        mockMvc.perform(get("/schd/delete").with(authenticated(alice))
                        .param("timeline_no", schedule.getSchd_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/schd/fix").with(authenticated(alice))
                        .param("timeline_no", schedule.getSchd_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/schd/delete").with(authenticated(alice))
                        .param("timeline_no", schedule.getSchd_no().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void scheduleAuthorCanEditAndDeleteWhileProjectOwnerCanFix() throws Exception {
        mockMvc.perform(post("/schd/update").with(authenticated(alice)).with(csrf())
                        .param("schd_no", schedule.getSchd_no().toString())
                        .param("pro_no", project.getPro_no().toString())
                        .param("schd_title", "updated")
                        .param("alert_time", "0")
                        .param("datetime", "2026-07-13 10:00   -   2026-07-13 11:00")
                        .param("defaultDate", "2026-07-12 10:00   -   2026-07-12 11:00"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/schd/fix").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", schedule.getSchd_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/schd/delete").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", schedule.getSchd_no().toString()))
                .andExpect(status().isOk());

        entityManager.flush();
        assertThat(schedule.getSchd_title()).isEqualTo("updated");
        assertThat(schedule.getSchd_fix_chk()).isEqualTo("y");
        assertThat(schedule.getSchd_del_chk()).isEqualTo("y");
    }

    @Test
    void voteRejectsForeignItemAndDuplicateSelectionWithoutMutation() throws Exception {
        mockMvc.perform(post("/vote/viu").with(authenticated(bob)).with(csrf())
                        .param("vote_no", vote.getVote_no().toString())
                        .param("vi_no", foreignVoteItem.getVi_no().toString()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/vote/viu").with(authenticated(bob)).with(csrf())
                        .param("vote_no", vote.getVote_no().toString())
                        .param("vi_no", voteItem.getVi_no().toString()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/vote/viu").with(authenticated(bob)).with(csrf())
                        .param("vote_no", vote.getVote_no().toString())
                        .param("vi_no", voteItem.getVi_no().toString()))
                .andExpect(status().isOk());

        entityManager.flush();
        assertThat(vote.getMemberList()).filteredOn(bob::equals).hasSize(1);
        assertThat(voteItem.getMemberList()).filteredOn(bob::equals).hasSize(1);
        assertThat(foreignVoteItem.getMemberList()).doesNotContain(bob);
    }

    @Test
    void outsiderCannotResetVoteAndVoteMutationsRequireSafeVerbAndCsrf() throws Exception {
        mockMvc.perform(post("/vote/resetVote").with(authenticated(mallory)).with(csrf())
                        .param("vote_no", vote.getVote_no().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/vote/delete").with(authenticated(alice))
                        .param("timeline_no", vote.getVote_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/vote/fix").with(authenticated(alice))
                        .param("timeline_no", vote.getVote_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/vote/viu").with(authenticated(bob))
                        .param("vote_no", vote.getVote_no().toString())
                        .param("vi_no", voteItem.getVi_no().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void voteRequiresProjectMembershipAndEnforcesAuthorAndOwnerRoles() throws Exception {
        mockMvc.perform(post("/vote/insert").with(authenticated(mallory)).with(csrf())
                        .param("pro_no", project.getPro_no().toString()).param("vote_title", "forged")
                        .param("vi_cont", "one").param("vote_end_time", "2026-07-20 10:00"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/vote/update").with(authenticated(bob)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("vote_no", vote.getVote_no().toString()).param("vote_title", "forged")
                        .param("vi_contList", "changed").param("vote_end_time", "2026-07-21 10:00"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/vote/delete").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", vote.getVote_no().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/vote/fix").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", vote.getVote_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/vote/fix").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", vote.getVote_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isOk());

        entityManager.flush();
        assertThat(vote.getVote_title()).isEqualTo("Alice vote");
        assertThat(vote.getVote_del_chk()).isEqualTo("n");
        assertThat(vote.getVote_fix_chk()).isEqualTo("y");
    }

    @Test
    void importantUsesAuthenticatedIdentityAndRejectsForeignProject() throws Exception {
        mockMvc.perform(post("/imp/insert").with(authenticated(bob)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("mem_id", mallory.getMem_id()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/imp/insert").with(authenticated(mallory)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("mem_id", bob.getMem_id()))
                .andExpect(status().isNotFound());

        entityManager.flush();
        Important bobImportant = importantRepository.getImpProList(bob.getMem_no());
        assertThat(bobImportant).isNotNull();
        assertThat(bobImportant.getMember()).isEqualTo(bob);
        assertThat(bobImportant.getProjectList()).contains(project);
        assertThat(importantRepository.getImpProList(mallory.getMem_no())).isNull();
    }

    @Test
    void importantMutationRejectsFormerGetAndMissingCsrf() throws Exception {
        mockMvc.perform(get("/imp/insert").with(authenticated(bob))
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/imp/insert").with(authenticated(bob))
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isForbidden());
    }

    private Member member(String id) {
        return Member.builder().mem_id(id).mem_pw("encoded-password").mem_name(id)
                .mem_nick(id).mem_chk("y").mem_alim_kind("none")
                .mem_pic_name("profile.png").mem_pic_path("").mem_pic_upload("profile.png")
                .mem_phone("010-0000-0000").mem_howjoin("test").role(Role.USER).build();
    }

    private RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }
}
