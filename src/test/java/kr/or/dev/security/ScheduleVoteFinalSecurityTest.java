package kr.or.dev.security;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.schedule.Schedule;
import kr.or.dev.entity.timeline.vote.Vote;
import kr.or.dev.entity.timeline.vote_item.VoteItem;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.ScheduleRepository;
import kr.or.dev.repository.VoteItemRepository;
import kr.or.dev.repository.VoteRepository;
import kr.or.dev.service.ScheduleService;
import kr.or.dev.service.VoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.NoSuchElementException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ScheduleVoteFinalSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired SpringTemplateEngine templateEngine;
    @Autowired MemberRepository memberRepository;
    @Autowired KindRepository kindRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired ScheduleRepository scheduleRepository;
    @Autowired VoteRepository voteRepository;
    @Autowired VoteItemRepository voteItemRepository;
    @Autowired ScheduleService scheduleService;
    @Autowired VoteService voteService;

    private Member alice;
    private Member bob;
    private Project project;
    private Schedule schedule;
    private Vote vote;
    private VoteItem firstItem;
    private VoteItem secondItem;

    @BeforeEach
    void setUp() {
        String fixture = UUID.randomUUID().toString();
        alice = memberRepository.save(member("alice-" + fixture + "@example.com"));
        bob = memberRepository.save(member("bob-" + fixture + "@example.com"));
        Kind kind = kindRepository.save(Kind.builder().kind_name("업무-" + fixture).build());
        project = projectRepository.save(Project.builder()
                .pro_name("calendar project").pro_cont("private").kind(kind).member(alice).build());
        project.addProjectMember(alice);
        project.addProjectMember(bob);
        schedule = scheduleRepository.save(Schedule.builder()
                .schd_title("<img src=x onerror=alert(1)>")
                .schd_loc("Seoul & <script>alert(1)</script>")
                .schd_memo("<svg onload=alert(1)>")
                .schd_start_time("2026-07-12 10:00")
                .schd_end_time("2026-07-12 11:00")
                .schd_alarm("2026-07-12 10:00")
                .project(project).member(alice).build());
        vote = voteRepository.save(Vote.builder()
                .vote_title("Choose one").vote_end_time("2026-07-20 10:00")
                .project(project).member(alice).build());
        firstItem = voteItemRepository.save(VoteItem.builder().vi_cont("one").vote(vote).build());
        secondItem = voteItemRepository.save(VoteItem.builder().vi_cont("two").vote(vote).build());
        vote.addVoteItem(firstItem);
        vote.addVoteItem(secondItem);
        projectRepository.flush();
    }

    @Test
    void calendarFiltersLargeMemberIdsByValueAndReturnsOnlyCalendarDto() throws Exception {
        Member highIdMember = null;
        for (int index = 0; index < 130; index++) {
            highIdMember = memberRepository.save(member("filler-" + UUID.randomUUID() + "@example.com"));
        }
        assertThat(highIdMember).isNotNull();
        assertThat(highIdMember.getMem_no()).isGreaterThan(127L);

        project.addProjectMember(highIdMember);
        Schedule highIdSchedule = scheduleRepository.save(Schedule.builder()
                .schd_title("large id schedule")
                .schd_start_time("2026-07-13 10:00")
                .schd_end_time("2026-07-13 11:00")
                .schd_alarm("2026-07-13 10:00")
                .project(project).member(highIdMember).build());
        projectRepository.flush();
        TestTransaction.flagForCommit();
        TestTransaction.end();
        assertThat(TestTransaction.isActive()).isFalse();

        mockMvc.perform(post("/schd/callSchd2")
                        .param("pro_no", project.getPro_no().toString())
                        .with(authenticated(highIdMember)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mySchedule.length()").value(1))
                .andExpect(jsonPath("$.mySchedule[0].schd_no").value(highIdSchedule.getSchd_no()))
                .andExpect(jsonPath("$.mySchedule[0].collectionList").doesNotExist())
                .andExpect(jsonPath("$.mySchedule[0].member").doesNotExist())
                .andExpect(jsonPath("$.mySchedule[0].project").doesNotExist());
    }

    @Test
    void renderedVoteEditFormBindsVoteItemsToUpdateDto() {
        TimeLine timeLine = new TimeLine();
        timeLine.setVote(vote);
        MockServletContext servletContext = new MockServletContext();
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        MockHttpServletResponse response = new MockHttpServletResponse();
        WebContext context = new WebContext(
                JakartaServletWebApplication.buildApplication(servletContext).buildExchange(request, response),
                Locale.KOREA,
                Map.of("timeLine", timeLine, "member", alice)
        );

        String rendered = templateEngine.process("fragments/project/timeline_vote", context);

        assertThat(rendered).contains("name=\"vi_contList\"");
        assertThat(rendered).contains("value=\"Choose one\"");
        assertThat(rendered).doesNotContain("name=\"vi_cont\"");
    }

    @Test
    void secondVoteSelectionIsRejectedWithoutMutatingEitherItem() throws Exception {
        mockMvc.perform(post("/vote/viu").with(authenticated(bob)).with(csrf())
                        .param("vote_no", vote.getVote_no().toString())
                        .param("vi_no", firstItem.getVi_no().toString()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/vote/viu").with(authenticated(bob)).with(csrf())
                        .param("vote_no", vote.getVote_no().toString())
                        .param("vi_no", secondItem.getVi_no().toString()))
                .andExpect(status().isBadRequest());

        voteRepository.flush();
        assertThat(firstItem.getMemberList()).containsExactly(bob);
        assertThat(secondItem.getMemberList()).doesNotContain(bob);
        assertThat(vote.getMemberList()).containsExactly(bob);
    }

    @Test
    void deletedScheduleAndVoteAreNotAvailableToMemberDetailPaths() {
        scheduleService.deleteSchd(schedule.getSchd_no(), alice.getMem_id());
        voteService.deleteVote(vote.getVote_no(), alice.getMem_id());

        assertThatThrownBy(() -> scheduleService.getSchdDetailForMember(schedule.getSchd_no(), alice.getMem_id()))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> voteService.getVoteDetailForMember(vote.getVote_no(), alice.getMem_id()))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void calendarTemplatesUseTextSafeDomAndDoNotShipMapKey() throws Exception {
        String fullCalendar = Files.readString(Path.of("src/main/resources/templates/fullCalendar.html"));
        String projectCalendar = Files.readString(Path.of("src/main/resources/templates/proFullCalendar.html"));
        String projectPage = Files.readString(Path.of("src/main/resources/templates/project/project.html"));

        assertThat(fullCalendar).doesNotContain(".html(");
        assertThat(projectCalendar).doesNotContain(".html(");
        assertThat(fullCalendar).contains("encodeURIComponent(r.schd_loc)");
        assertThat(projectCalendar).contains("encodeURIComponent(r.schd_loc)");
        assertThat(projectCalendar).doesNotContain("r.place");
        assertThat(projectPage).doesNotContain("maps.googleapis.com", "googleMap.js", "AIza");
        assertThat(Path.of("src/main/resources/static/js/googleMap.js")).doesNotExist();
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
