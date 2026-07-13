package kr.or.dev.security;

import jakarta.persistence.EntityManager;
import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.entity.Role;
import kr.or.dev.entity.group.kind.Kind;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.task.Task;
import kr.or.dev.entity.timeline.todo.Todo;
import kr.or.dev.entity.timeline.todo_item.TodoItem;
import kr.or.dev.repository.KindRepository;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.TaskRepository;
import kr.or.dev.repository.TodoItemRepository;
import kr.or.dev.repository.TodoRepository;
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
class TaskTodoAuthorizationSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired EntityManager entityManager;
    @Autowired MemberRepository memberRepository;
    @Autowired KindRepository kindRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired TaskRepository taskRepository;
    @Autowired TodoRepository todoRepository;
    @Autowired TodoItemRepository todoItemRepository;

    private Member alice;
    private Member bob;
    private Member mallory;
    private Project project;
    private Project foreignProject;
    private Task task;
    private Todo todo;
    private TodoItem todoItem;

    @BeforeEach
    void setUp() {
        alice = memberRepository.save(member("alice@example.com"));
        bob = memberRepository.save(member("bob@example.com"));
        mallory = memberRepository.save(member("mallory@example.com"));
        Kind kind = kindRepository.save(Kind.builder().kind_name("work").build());
        project = projectRepository.save(Project.builder().pro_name("p1").pro_cont("p1").kind(kind).member(alice).build());
        project.addProjectMember(alice);
        project.addProjectMember(bob);
        foreignProject = projectRepository.save(Project.builder().pro_name("p2").pro_cont("p2").kind(kind).member(mallory).build());
        foreignProject.addProjectMember(mallory);
        task = taskRepository.save(Task.builder().task_title("task").task_state("요청").task_cont("before")
                .task_start_date("").task_end_date("").task_rate(0).task_priority("보통")
                .project(project).member(alice).build());
        task.addTaskMember(bob);
        todo = todoRepository.save(Todo.builder().todo_title("todo").project(project).member(alice).build());
        todoItem = todoItemRepository.save(TodoItem.builder().ti_cont("item").ti_date("").toMember(bob).fromMember(alice).build());
        todo.addTodoItem(todoItem);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void outsiderCannotCreateTaskInForeignProject() throws Exception {
        mockMvc.perform(post("/task/insert").with(authenticated(mallory)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("task_title", "forged").param("task_state", "요청")
                        .param("task_cont", "x").param("task_start_date", "").param("task_end_date", "")
                        .param("task_rate", "0").param("task_priority", "보통"))
                .andExpect(status().isNotFound());
        assertThat(taskRepository.findAll())
                .noneMatch(candidate -> "forged".equals(candidate.getTask_title()));
    }

    @Test
    void outsiderCannotReadProjectTasks() throws Exception {
        mockMvc.perform(get("/task/proTask").with(authenticated(mallory))
                        .param("pro_no", project.getPro_no().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void assignedMemberCanChangeTaskState() throws Exception {
        mockMvc.perform(post("/task/state").with(authenticated(bob)).with(csrf())
                        .param("task_no", task.getTask_no().toString()).param("task_state", "완료"))
                .andExpect(status().isOk());
        assertThat(reloadTask().getTask_state()).isEqualTo("완료");
    }

    @Test
    void unassignedProjectMemberCannotChangeTaskState() throws Exception {
        Member charlie = memberRepository.save(member("charlie@example.com"));
        projectRepository.findById(project.getPro_no()).orElseThrow().addProjectMember(charlie);
        entityManager.flush();
        mockMvc.perform(post("/task/state").with(authenticated(charlie)).with(csrf())
                        .param("task_no", task.getTask_no().toString()).param("task_state", "완료"))
                .andExpect(status().isForbidden());
        assertThat(reloadTask().getTask_state()).isEqualTo("요청");
    }

    @Test
    void nonAuthorCannotDeleteTask() throws Exception {
        mockMvc.perform(post("/task/delete").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", task.getTask_no().toString()))
                .andExpect(status().isForbidden());
        assertThat(reloadTask().getTask_del_chk()).isEqualTo("n");
    }

    @Test
    void onlyProjectOwnerCanFixTask() throws Exception {
        mockMvc.perform(post("/task/fix").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", task.getTask_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/task/fix").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", task.getTask_no().toString()).param("fix_chk", "y"))
                .andExpect(status().isOk());
        assertThat(reloadTask().getTask_fix_chk()).isEqualTo("y");
    }

    @Test
    void outsiderCannotCreateTodoInForeignProject() throws Exception {
        mockMvc.perform(post("/todo/insert").with(authenticated(mallory)).with(csrf())
                        .param("pro_no", project.getPro_no().toString()).param("todo_title", "forged")
                        .param("ti_cont", "x").param("ti_date", "2026-07-12").param("ti_mem_id", mallory.getMem_id()))
                .andExpect(status().isNotFound());
        assertThat(todoRepository.findAll()).hasSize(1);
    }

    @Test
    void nonAuthorCannotDeleteTodo() throws Exception {
        mockMvc.perform(post("/todo/delete").with(authenticated(bob)).with(csrf())
                        .param("timeline_no", todo.getTodo_no().toString()))
                .andExpect(status().isForbidden());
        assertThat(todoRepository.findById(todo.getTodo_no()).orElseThrow().getTodo_del_chk()).isEqualTo("n");
    }

    @Test
    void assignedMemberCanCompleteOwnTodoItem() throws Exception {
        mockMvc.perform(post("/todo/todoItemUpdate").with(authenticated(bob)).with(csrf())
                        .param("todo_no", todo.getTodo_no().toString()).param("ti_no", todoItem.getTi_no().toString())
                        .param("ti_cont", "item").param("ti_chk", "y").param("todo_rate", "100"))
                .andExpect(status().isOk());
        assertThat(reloadTodoItem().getTi_chk()).isEqualTo("y");
    }

    @Test
    void mismatchedTodoItemParentIsRejectedAtomically() throws Exception {
        Todo otherTodo = todoRepository.save(Todo.builder().todo_title("other").project(project).member(alice).build());
        entityManager.flush();
        mockMvc.perform(post("/todo/todoItemUpdate").with(authenticated(bob)).with(csrf())
                        .param("todo_no", otherTodo.getTodo_no().toString()).param("ti_no", todoItem.getTi_no().toString())
                        .param("ti_cont", "changed").param("ti_chk", "y").param("todo_rate", "100"))
                .andExpect(status().isNotFound());
        assertThat(reloadTodoItem().getTi_cont()).isEqualTo("item");
        assertThat(todoRepository.findById(todo.getTodo_no()).orElseThrow().getTodo_rate()).isZero();
    }

    @Test
    void mutationsRequireCsrfAndLegacyGetRoutesAreDisabled() throws Exception {
        mockMvc.perform(post("/task/state").with(authenticated(alice))
                        .param("task_no", task.getTask_no().toString()).param("task_state", "완료"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/todo/todoItemUpdate").with(authenticated(bob))
                        .param("todo_no", todo.getTodo_no().toString()).param("ti_no", todoItem.getTi_no().toString())
                        .param("ti_cont", "item").param("ti_chk", "y").param("todo_rate", "100"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/task/state").with(authenticated(alice))).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/task/rate").with(authenticated(alice))).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/task/delete").with(authenticated(alice))).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/task/fix").with(authenticated(alice))).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/todo/delete").with(authenticated(alice))).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/todo/fix").with(authenticated(alice))).andExpect(status().isMethodNotAllowed());
        assertThat(reloadTask().getTask_state()).isEqualTo("요청");
    }

    @Test
    void invalidTaskStateRateAndFixValuesAreRejected() throws Exception {
        mockMvc.perform(post("/task/state").with(authenticated(alice)).with(csrf())
                        .param("task_no", task.getTask_no().toString()).param("task_state", "admin-only"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/task/rate").with(authenticated(alice)).with(csrf())
                        .param("task_no", task.getTask_no().toString()).param("task_rate", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/task/fix").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", task.getTask_no().toString()).param("fix_chk", "maybe"))
                .andExpect(status().isBadRequest());
        assertThat(reloadTask().getTask_state()).isEqualTo("요청");
        assertThat(reloadTask().getTask_rate()).isZero();
        assertThat(reloadTask().getTask_fix_chk()).isEqualTo("n");
    }

    @Test
    void invalidTaskValuesAreRejectedOnCreateAndFullUpdate() throws Exception {
        mockMvc.perform(post("/task/insert").with(authenticated(alice)).with(csrf())
                        .param("pro_no", project.getPro_no().toString()).param("task_title", "invalid")
                        .param("task_state", "invalid").param("task_cont", "x")
                        .param("task_start_date", "").param("task_end_date", "")
                        .param("task_rate", "-1").param("task_priority", "보통"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/task/update").with(authenticated(alice)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("task_no", task.getTask_no().toString()).param("task_title", "invalid")
                        .param("task_state", "invalid").param("task_cont", "x")
                        .param("task_start_date", "").param("task_end_date", "")
                        .param("task_rate", "-1").param("task_priority", "보통"))
                .andExpect(status().isBadRequest());
        assertThat(taskRepository.findAll())
                .noneMatch(candidate -> "invalid".equals(candidate.getTask_title()));
        assertThat(reloadTask().getTask_title()).isEqualTo("task");
    }

    @Test
    void deletedTaskAndTodoRejectFurtherMutations() throws Exception {
        taskRepository.findById(task.getTask_no()).orElseThrow().deleteTask();
        todoRepository.findById(todo.getTodo_no()).orElseThrow().deleteTodo();
        entityManager.flush();

        mockMvc.perform(post("/task/state").with(authenticated(alice)).with(csrf())
                        .param("task_no", task.getTask_no().toString()).param("task_state", "완료"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/todo/todoItemUpdate").with(authenticated(bob)).with(csrf())
                        .param("todo_no", todo.getTodo_no().toString()).param("ti_no", todoItem.getTi_no().toString())
                        .param("ti_cont", "item").param("ti_chk", "y").param("todo_rate", "100"))
                .andExpect(status().isNotFound());
    }

    @Test
    void todoCompletionFlagIsValidatedAndRateIsComputedFromPersistedItems() throws Exception {
        TodoItem second = todoItemRepository.save(TodoItem.builder().ti_cont("second").ti_date("")
                .toMember(bob).fromMember(alice).build());
        todoRepository.findById(todo.getTodo_no()).orElseThrow().addTodoItem(second);
        entityManager.flush();

        mockMvc.perform(post("/todo/todoItemUpdate").with(authenticated(bob)).with(csrf())
                        .param("todo_no", todo.getTodo_no().toString()).param("ti_no", todoItem.getTi_no().toString())
                        .param("ti_cont", "item").param("ti_chk", "invalid").param("todo_rate", "100"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/todo/todoItemUpdate").with(authenticated(bob)).with(csrf())
                        .param("todo_no", todo.getTodo_no().toString()).param("ti_no", todoItem.getTi_no().toString())
                        .param("ti_cont", "item").param("ti_chk", "y").param("todo_rate", "100"))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        assertThat(todoRepository.findById(todo.getTodo_no()).orElseThrow().getTodo_rate()).isEqualTo(50);
    }

    @Test
    void sameAssigneeCanOwnMultipleTodoItemsOnCreateAndUpdate() throws Exception {
        mockMvc.perform(post("/todo/insert").with(authenticated(alice)).with(csrf())
                        .param("pro_no", project.getPro_no().toString()).param("todo_title", "repeated")
                        .param("ti_cont", "one", "two").param("ti_date", "", "")
                        .param("ti_mem_id", bob.getMem_id(), bob.getMem_id()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/todo/update").with(authenticated(alice)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("todo_no", todo.getTodo_no().toString()).param("todo_title", "updated")
                        .param("ti_contList", "one", "two").param("ti_dateList", "", "")
                        .param("ti_mem_idList", bob.getMem_id(), bob.getMem_id()))
                .andExpect(status().isOk());
        entityManager.flush();
    }

    @Test
    void replacingTodoItemsRecomputesRateFromNewPersistedState() throws Exception {
        mockMvc.perform(post("/todo/todoItemUpdate").with(authenticated(bob)).with(csrf())
                        .param("todo_no", todo.getTodo_no().toString()).param("ti_no", todoItem.getTi_no().toString())
                        .param("ti_cont", "item").param("ti_chk", "y").param("todo_rate", "0"))
                .andExpect(status().isOk());
        assertThat(todoRepository.findById(todo.getTodo_no()).orElseThrow().getTodo_rate()).isEqualTo(100);

        mockMvc.perform(post("/todo/update").with(authenticated(alice)).with(csrf())
                        .param("pro_no", project.getPro_no().toString())
                        .param("todo_no", todo.getTodo_no().toString()).param("todo_title", "updated")
                        .param("ti_contList", "replacement").param("ti_dateList", "2026-07-13")
                        .param("ti_mem_idList", bob.getMem_id()))
                .andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();
        assertThat(todoRepository.findById(todo.getTodo_no()).orElseThrow().getTodo_rate()).isZero();
    }

    @Test
    void invalidTodoFixValueIsRejected() throws Exception {
        mockMvc.perform(post("/todo/fix").with(authenticated(alice)).with(csrf())
                        .param("timeline_no", todo.getTodo_no().toString()).param("fix_chk", "maybe"))
                .andExpect(status().isBadRequest());
        assertThat(todoRepository.findById(todo.getTodo_no()).orElseThrow().getTodo_fix_chk()).isEqualTo("n");
    }

    private Task reloadTask() {
        entityManager.flush(); entityManager.clear();
        return taskRepository.findById(task.getTask_no()).orElseThrow();
    }

    private TodoItem reloadTodoItem() {
        entityManager.flush(); entityManager.clear();
        return todoItemRepository.findById(todoItem.getTi_no()).orElseThrow();
    }

    private Member member(String id) {
        return Member.builder().mem_id(id).mem_name(id).mem_nick(id).mem_pw("encoded-password")
                .mem_chk("y").mem_alim_kind("none").mem_pic_name("profile.png").mem_pic_path("")
                .mem_pic_upload("profile.png").mem_phone("010-0000-0000").mem_howjoin("test").role(Role.USER).build();
    }

    private RequestPostProcessor authenticated(Member member) {
        return SecurityMockMvcRequestPostProcessors.user(new UserDetailsImpl(member));
    }
}
