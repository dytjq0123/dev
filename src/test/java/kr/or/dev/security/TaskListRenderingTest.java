package kr.or.dev.security;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.controller.TaskController;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.task.Task;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class TaskListRenderingTest {

    @Autowired TaskController taskController;
    @Autowired MockMvc mockMvc;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired MemberRepository memberRepository;
    @Autowired KindRepository kindRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired TaskRepository taskRepository;

    private Member owner;
    private Long projectNo;

    @BeforeEach
    void setUp() {
        owner = new TransactionTemplate(transactionManager).execute(status -> {
            String id = "task-render-" + UUID.randomUUID() + "@example.com";
            Member savedOwner = memberRepository.save(member(id));
            Member assignee = memberRepository.save(member("assignee-" + id));
            Kind kind = kindRepository.save(Kind.builder().kind_name("업무").build());
            Project project = projectRepository.save(Project.builder().pro_name("render project")
                    .pro_cont("render").kind(kind).member(savedOwner).build());
            project.addProjectMember(savedOwner);
            project.addProjectMember(assignee);
            Task task = taskRepository.save(Task.builder().task_title("render task").task_state("요청")
                    .task_cont("render").task_start_date("").task_end_date("").task_rate(0)
                    .task_priority("보통").project(project).member(savedOwner).build());
            task.addTaskMember(assignee);
            projectRepository.flush();
            taskRepository.flush();
            projectNo = project.getPro_no();
            return savedOwner;
        });
    }

    @Test
    void taskAllAssociationsRenderOutsideTransaction() {
        assertThat(TestTransaction.isActive()).isFalse();
        ConcurrentModel model = new ConcurrentModel();
        taskController.taskAllList(new UserDetailsImpl(owner), model);
        assertTaskListCanRender(model);
    }

    @Test
    void projectTaskAssociationsRenderOutsideTransaction() {
        assertThat(TestTransaction.isActive()).isFalse();
        ConcurrentModel model = new ConcurrentModel();
        taskController.proTaskList(projectNo, new UserDetailsImpl(owner), model);
        assertTaskListCanRender(model);
    }

    @Test
    void taskAllViewRendersOutsideTransaction() throws Exception {
        mockMvc.perform(get("/task/taskAll")
                        .with(SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(owner))))
                .andExpect(status().isOk());
    }

    @Test
    void projectTaskViewRendersOutsideTransaction() throws Exception {
        mockMvc.perform(get("/task/proTask").param("pro_no", projectNo.toString())
                        .with(SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(owner))))
                .andExpect(status().isOk());
    }

    private void assertTaskListCanRender(ConcurrentModel model) {
        List<?> tasks = (List<?>) model.getAttribute("taskList");
        assertThat(tasks).singleElement().satisfies(value -> {
            Task task = (Task) value;
            assertThat(task.getProject().getPro_name()).isEqualTo("render project");
            assertThat(task.getMember().getMem_nick()).isEqualTo(owner.getMem_nick());
            assertThat(task.getMemberList()).singleElement();
        });
    }

    private Member member(String id) {
        return Member.builder().mem_id(id).mem_name(id).mem_nick(id).mem_pw("encoded-password")
                .mem_chk("y").mem_alim_kind("none").mem_pic_name("profile.png").mem_pic_path("")
                .mem_pic_upload("profile.png").mem_phone("010-0000-0000").mem_howjoin("test")
                .role(Role.USER).build();
    }
}
