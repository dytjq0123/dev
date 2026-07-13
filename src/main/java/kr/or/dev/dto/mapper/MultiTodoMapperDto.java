package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class MultiTodoMapperDto {

    private List<TodoItemMapperDto> tiList = new ArrayList<>();

    private List<TodoItemMapperDto> tiUpdateList = new ArrayList<>();
}
