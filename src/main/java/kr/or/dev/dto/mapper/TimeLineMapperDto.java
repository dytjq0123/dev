package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class TimeLineMapperDto {

    private BasicMapperDto basicMapperDto;

    private ScheduleMapperDto scheduleMapperDto;

    private TaskMapperDto taskMapperDto;

    private List<TaskUserMapperDto> taskUserMapperDtoList = new ArrayList<>();

    private TodoMapperDto todoMapperDto;

    private List<TodoItemMapperDto> todoItemMapperDtoList = new ArrayList<>();

    private VoteMapperDto voteMapperDto;

    private List<VoteItemMapperDto> voteItemMapperDtoList = new ArrayList<>();

    private List<FilesMapperDto> filesMapperDtoList = new ArrayList<>();

    private List<Map> repList = new ArrayList<>();

    private String mem_id;
    private String mem_nick;
    private LocalDateTime time;
    private String fix_chk;
    private int coll_chk;
}
