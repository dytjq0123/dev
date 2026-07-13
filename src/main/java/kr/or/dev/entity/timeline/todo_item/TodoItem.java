package kr.or.dev.entity.timeline.todo_item;

import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.todo.Todo;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import jakarta.persistence.*;

@Entity
@Getter
@NoArgsConstructor
public class TodoItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long ti_no;			        // 할일항목번호
    private String ti_cont;		        // 할일내용
    private String ti_date;		        // 할일일자
    private String ti_chk;		        // 완료유무

    @JoinColumn(name = "todo_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Todo todo;		            // 할일번호

    @JoinColumn(name = "to_mem_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Member toMember;	        // 지정된 담당자

    @JoinColumn(name = "from_mem_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Member fromMember;	        // 작성자

    @Transient
    private boolean finish;             // 날짜 지났는지 여부

    @Builder
    public TodoItem(String ti_cont, String ti_date, Member toMember, Member fromMember) {
        this.ti_cont = ti_cont;
        this.ti_date = ti_date;
        this.ti_chk = "n";
        this.toMember = toMember;
        this.fromMember = fromMember;
    }

    public void updateTodoItem(String ti_cont, String ti_chk) {
        this.ti_cont = ti_cont;
        this.ti_chk = ti_chk;
    }

    public void addTodo(Todo todo) {
        this.todo = todo;
    }

    public void setFinish(boolean finish) {
        this.finish = finish;
    }

}
