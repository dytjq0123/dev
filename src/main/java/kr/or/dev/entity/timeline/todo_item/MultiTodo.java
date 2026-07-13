package kr.or.dev.entity.timeline.todo_item;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class MultiTodo {

    private List<TodoItem> tiList = new ArrayList<>();

    private List<TodoItem> tiUpdateList = new ArrayList<>();
}
