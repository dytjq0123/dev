package kr.or.dev.entity.timeline.vote_item;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class MultiVote {

    private List<VoteItem> viList = new ArrayList<>();

    private List<VoteItem> updateViList = new ArrayList<>();
}
