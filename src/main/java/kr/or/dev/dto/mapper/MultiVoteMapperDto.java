package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class MultiVoteMapperDto {

    private List<VoteItemMapperDto> viList = new ArrayList<>();

    private List<VoteItemMapperDto> updateViList = new ArrayList<>();
}
