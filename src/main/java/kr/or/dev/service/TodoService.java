package kr.or.dev.service;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.timeline.todo.TodoItemUpdateDto;
import kr.or.dev.dto.timeline.todo.TodoUpdateDto;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.todo.Todo;
import kr.or.dev.entity.timeline.todo_item.TodoItem;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.TodoItemRepository;
import kr.or.dev.repository.TodoRepository;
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
public class TodoService {

    private final TodoRepository todoRepository;

    private final ProjectRepository projectRepository;

    private final MemberRepository memberRepository;

    private final TodoItemRepository todoItemRepository;

    private final ProjectService projectService;

    public long insertTodo(Long pro_no,
                           String todo_title,
                           List<String> ti_contList,
                           List<String> ti_dateList,
                           List<String> ti_mem_idList,
                           UserDetailsImpl userDetails) {

        Member fromMember = userDetails.getMember();

        Project project = projectService.getProDetailForMember(pro_no, fromMember.getMem_id());

        validateTodoItems(project, ti_contList, ti_dateList, ti_mem_idList);

        Todo saveTodo = todoRepository.save(Todo.builder()
                .todo_title(todo_title)
                .member(fromMember)
                .project(project)
                .build());

        if(ti_contList != null){
            for(int i = 0; i < ti_contList.size(); i++){
                Member toMember = requireProjectMember(project, ti_mem_idList.get(i));
                TodoItem saveTodoItem = todoItemRepository.save(TodoItem.builder()
                        .ti_cont(ti_contList.get(i))
                        .ti_date(ti_dateList.get(i))
                        .toMember(toMember)
                        .fromMember(fromMember)
                        .build());
                saveTodo.addTodoItem(saveTodoItem);
            }
        }

        return saveTodo.getTodo_no();
    }

    public void updateTodo(TodoUpdateDto todoUpdateDto, String actorMemberId) {
        Todo findTodo = requireVisibleTodo(todoUpdateDto.getTodo_no(), actorMemberId);
        requireAuthor(findTodo, actorMemberId);
        if (!findTodo.getProject().getPro_no().equals(todoUpdateDto.getPro_no())) {
            throw todoNotFound();
        }

        validateTodoItems(findTodo.getProject(), todoUpdateDto.getTi_contList(),
                todoUpdateDto.getTi_dateList(), todoUpdateDto.getTi_mem_idList());
        findTodo.updateTodo(todoUpdateDto.getTodo_title(), 0);
        for (TodoItem todoItem : new ArrayList<>(findTodo.getTodoItemList())) {
            findTodo.remTodoItem(todoItem);
            todoItemRepository.delete(todoItem);
        }

//        if(todoUpdateDto.getTiNoDelList().size() > 0){
//
//            for (Long ti_no : todoUpdateDto.getTiNoDelList()) {
//                TodoItem todoItem = todoItemRepository.findById(ti_no).get();
//                findTodo.remTodoItem(todoItem);
//                todoItemRepository.delete(todoItem);
//            }
//        }

        if(todoUpdateDto.getTi_contList().size() > 0){
            for(int i = 0; i < todoUpdateDto.getTi_contList().size(); i++){
                if(findTodo.getTodoItemList().size() < 6){
                    Member toMember = requireProjectMember(findTodo.getProject(), todoUpdateDto.getTi_mem_idList().get(i));
                    TodoItem saveTodoItem = todoItemRepository.save(TodoItem.builder()
                            .ti_cont(todoUpdateDto.getTi_contList().get(i))
                            .ti_date(todoUpdateDto.getTi_dateList().get(i))
                            .toMember(toMember)
                            .fromMember(findTodo.getMember())
                            .build());
                    if(findTodo.getTodoItemList().size() < 6){
                        findTodo.addTodoItem(saveTodoItem);
                    }
                }
            }
        }
    }

    public Todo deleteTodo(Long todo_no, String actorMemberId) {
        Todo findTodo = requireVisibleTodo(todo_no, actorMemberId);
        requireAuthor(findTodo, actorMemberId);

        findTodo.deleteTodo();
        return findTodo;
    }

    public Todo getTodoDetailForMember(Long todoNo, String actorMemberId) {
        return requireVisibleTodo(todoNo, actorMemberId);
    }

    public List<TimeLine> getTodoProList(Long pro_no, Member member) {
        List<TimeLine> resultList = new ArrayList<>();

        Project project = projectRepository.findById(pro_no).get();

        project.getTodoList().forEach(todo -> {
            if(todo.getTodo_del_chk().equals("n")){
                TimeLine newTl = new TimeLine();
                newTl.setTodo(todo);
                newTl.setMember(todo.getMember());
                newTl.setFix_chk(todo.getTodo_fix_chk());

                todo.getReplyList().forEach(reply -> {
                    if(reply.getRep_del_chk().equals("n")){
                        newTl.addReplyList(reply);
                    }
                });
                newTl.setTime(todo.getCreateDate());
                if(member.getCollection() != null){
                    if(member.getCollection().getTodoList().contains(todo)){
                        newTl.setColl_chk(1);
                    }
                }
                resultList.add(newTl);
            }
        });

        return resultList;
    }

//    public List<TimeLine> getTodoCollList(Long mem_no) {
//        Member member = memberRepository.findById(mem_no).get();
//
//        List<TimeLine> resultList = new ArrayList<>();
//
//        member.getCollectionList().forEach(collection -> {
//            TimeLine newTl = new TimeLine();
//            newTl.setTodo(collection.getTodo());
//            newTl.setMember(collection.getTodo().getMember());
//            newTl.setFix_chk(collection.getTodo().getTodo_fix_chk());
//            newTl.setReplyList(collection.getTodo().getReplyList());
//            resultList.add(newTl);
//        });
//
//        return resultList;
//
//    }

    public List<TimeLine> getMyTodoList(Long mem_no) {
        List<TimeLine> resultList = new ArrayList<>();

        Member member = memberRepository.findById(mem_no).get();

        member.getTodoList().forEach(todo -> {
            TimeLine newTl = new TimeLine();
            newTl.setTodo(todo);
            newTl.setMember(todo.getMember());
            newTl.setReplyList(todo.getReplyList());
            resultList.add(newTl);
        });

        return resultList;
    }

    public Todo fixChkTodo(Long todo_no, String todo_fix_chk, String actorMemberId) {
        Todo todo = requireVisibleTodo(todo_no, actorMemberId);
        if (!todo.getProject().isOwnedBy(actorMemberId)) {
            throw new AccessDeniedException("프로젝트 소유자만 할 일을 고정할 수 있습니다.");
        }
        validateYesNo(todo_fix_chk, "할 일 고정 상태");
        todo.fixChkTodo(todo_fix_chk);
        return todo;
    }

    public void todoItemUpdate(TodoItemUpdateDto todoItemUpdateDto, String actorMemberId) {
        Todo todo = requireVisibleTodo(todoItemUpdateDto.getTodo_no(), actorMemberId);
        TodoItem todoItem = todoItemRepository.findById(todoItemUpdateDto.getTi_no())
                .orElseThrow(this::todoNotFound);
        if (todoItem.getTodo() == null || !todoItem.getTodo().getTodo_no().equals(todo.getTodo_no())) {
            throw todoNotFound();
        }
        boolean author = todo.getMember().getMem_id().equals(actorMemberId);
        boolean assigned = todoItem.getToMember().getMem_id().equals(actorMemberId);
        boolean projectOwner = todo.getProject().isOwnedBy(actorMemberId);
        if (!author && !assigned && !projectOwner) {
            throw new AccessDeniedException("할 일 작성자, 담당자 또는 프로젝트 소유자만 완료 상태를 변경할 수 있습니다.");
        }
        if (!author && !projectOwner && !todoItem.getTi_cont().equals(todoItemUpdateDto.getTi_cont())) {
            throw new AccessDeniedException("담당자는 할 일 내용은 변경할 수 없습니다.");
        }
        validateYesNo(todoItemUpdateDto.getTi_chk(), "할 일 완료 상태");
        todoItem.updateTodoItem(todoItemUpdateDto.getTi_cont(), todoItemUpdateDto.getTi_chk());
        int itemCount = todo.getTodoItemList().size();
        long completedCount = todo.getTodoItemList().stream()
                .filter(item -> "y".equals(item.getTi_chk()))
                .count();
        int calculatedRate = itemCount == 0 ? 0 : (int) (completedCount * 100 / itemCount);
        todo.updateTodo("", calculatedRate);

    }

    private Todo requireVisibleTodo(Long todoNo, String actorMemberId) {
        Todo todo = todoRepository.findById(todoNo).orElseThrow(this::todoNotFound);
        if (!"n".equals(todo.getTodo_del_chk())) {
            throw todoNotFound();
        }
        projectService.getProDetailForMember(todo.getProject().getPro_no(), actorMemberId);
        return todo;
    }

    private void requireAuthor(Todo todo, String actorMemberId) {
        if (!todo.getMember().getMem_id().equals(actorMemberId)) {
            throw new AccessDeniedException("할 일 작성자만 이 작업을 수행할 수 있습니다.");
        }
    }

    private Member requireProjectMember(Project project, String memberId) {
        if (!project.isOwnedBy(memberId) && !project.hasMember(memberId)) {
            throw todoNotFound();
        }
        return memberRepository.findByMemId(memberId).orElseThrow(this::todoNotFound);
    }

    private void validateTodoItems(Project project,
                                   List<String> contents,
                                   List<String> dates,
                                   List<String> memberIds) {
        if (contents == null && dates == null && memberIds == null) {
            return;
        }
        if (contents == null || dates == null || memberIds == null
                || contents.size() != dates.size() || contents.size() != memberIds.size() || contents.size() > 6) {
            throw new IllegalArgumentException("할 일 항목 입력이 올바르지 않습니다.");
        }
        memberIds.forEach(memberId -> requireProjectMember(project, memberId));
    }

    private void validateYesNo(String value, String fieldName) {
        if (!"y".equals(value) && !"n".equals(value)) {
            throw new IllegalArgumentException(fieldName + " 값이 올바르지 않습니다.");
        }
    }

    private NoSuchElementException todoNotFound() {
        return new NoSuchElementException("Not Found Todo");
    }
}
