package kr.or.dev.entity.timeline.pick;

import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.basic.Basic;
import kr.or.dev.entity.timeline.schedule.Schedule;
import kr.or.dev.entity.timeline.task.Task;
import kr.or.dev.entity.timeline.todo.Todo;
import kr.or.dev.entity.timeline.vote.Vote;
import lombok.Getter;
import lombok.NoArgsConstructor;

import jakarta.persistence.*;

@Entity
@Getter
@NoArgsConstructor
public class Pick {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long pick_no;		// 지정한글번호

    @JoinColumn(name = "mem_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Member member;		// 지정된회원

    @JoinColumn(name = "basic_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Basic basic;

    @JoinColumn(name = "task_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Task task;

    @JoinColumn(name = "schd_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Schedule schedule;

    @JoinColumn(name = "todo_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Todo todo;

    @JoinColumn(name = "vote_no")
    @ManyToOne(fetch = FetchType.LAZY)
    private Vote vote;

//    @JoinColumn(name = "tl_no")
//    @ManyToOne(fetch = FetchType.LAZY)
//    private TimeLine timeLine;
}
