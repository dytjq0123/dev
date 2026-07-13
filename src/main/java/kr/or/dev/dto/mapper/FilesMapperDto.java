package kr.or.dev.dto.mapper;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class FilesMapperDto implements Comparable<FilesMapperDto>{

    private Long files_no;			// 파일번호(pk)
    private String files_name;		// 파일명
    private String files_path;		// 파일경로
    private String files_upload;	// 업로드파일명
    private String files_size;		// 파일크기
    private String files_kind;		// 첨부 구분
    private LocalDateTime files_time;		// 작성일시
    private int basic_no;			// 일반글번호
    private int task_no;			// 업무글번호
    private int rep_no;				// 댓글번호
    private int post_no;			// 게시글번호
    private String pro_name;		// 프로젝트명
    private String mem_nick;		// 작성자

    @Override
    public int compareTo(FilesMapperDto o) {
        return o.getFiles_time().compareTo(files_time);
    }
}
