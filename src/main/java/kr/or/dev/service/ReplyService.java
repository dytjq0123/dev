package kr.or.dev.service;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.timeline.reply.ReplyInsertDto;
import kr.or.dev.dto.timeline.reply.ReplyUpdateDto;
import kr.or.dev.entity.files.Files;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.reply.Reply;
import kr.or.dev.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class ReplyService {

    private final ReplyRepository replyRepository;

    private final BasicRepository basicRepository;

    private final TaskRepository taskRepository;

    private final ScheduleRepository scheduleRepository;

    private final TodoRepository todoRepository;

    private final VoteRepository voteRepository;

    private final FilesService filesService;

    private final ProjectService projectService;

    @Value("${uploadFile.path}")
    private String uploadFolder;

    public long insertRep(ReplyInsertDto replyInsertDto,
                          List<MultipartFile> fileList,
                          List<MultipartFile> imgList,
                          UserDetailsImpl userDetails) throws IOException {

        Member member = userDetails.getMember();

        TimeLine timeLine = new TimeLine();
        Project project = projectService.getProDetailForMember(replyInsertDto.getPro_no(), member.getMem_id());

        String timeline_col = replyInsertDto.getTimeline_col();
        Long timeline_no = replyInsertDto.getTimeline_no();
        String rep_cont = replyInsertDto.getRep_cont();

        if(timeline_col.equals("basic_no")){
            timeLine.setBasic(basicRepository.findById(timeline_no).get());
        }else if(timeline_col.equals("task_no")){
            timeLine.setTask(taskRepository.findById(timeline_no).get());
        }else if(timeline_col.equals("schd_no")){
            timeLine.setSchedule(scheduleRepository.findById(timeline_no).get());
        }else if(timeline_col.equals("todo_no")){
            timeLine.setTodo(todoRepository.findById(timeline_no).get());
        }else if(timeline_col.equals("vote_no")){
            timeLine.setVote(voteRepository.findById(timeline_no).get());
        }else {
            throw new java.util.NoSuchElementException("Not Found Timeline");
        }
        if (!targetProject(timeLine).getPro_no().equals(project.getPro_no())) {
            throw new java.util.NoSuchElementException("Not Found Timeline");
        }


        Reply saveReply = replyRepository.save(Reply.builder()
                .rep_cont(rep_cont)
                .member(member)
                .timeLine(timeLine)
                .build());

        String files_path = uploadFolder;	// 파일 경로
        String files_name = "";
        String files_upload = "";	// 파일 업로드명
        String files_size = "";
        Map paramMap;

        DecimalFormat df = new DecimalFormat("#,###.0");
        DecimalFormat df1 = new DecimalFormat("#,###");

        // 첨부파일 List
        if(fileList != null) {
            for (MultipartFile artFile : fileList) {

                if (!artFile.isEmpty()) {

                    files_name = artFile.getOriginalFilename();		// 파일 이름
                    files_upload = UUID.randomUUID().toString();	// 파일 업로드명

                    // 파일 크기
                    double fileSize = artFile.getSize();
                    files_size = df1.format(fileSize) + " byte";

                    if (Math.round(fileSize*10)/10 >= 1024) {
                        fileSize = fileSize/1024;
                        files_size = df.format(fileSize) + " KB";
                    }
                    if (Math.round(fileSize*10)/10 >= 1024) {
                        files_size = df.format(fileSize/1024) + " MB";
                    }

                    // paramMap setting
                    paramMap = new HashMap<String, Object>();
                    paramMap.put("timeline_col", "reply_no");
                    paramMap.put("timeline_col_val", saveReply);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("file")
                            .paramMap(paramMap)
                            .project(project)
                            .member(member)
                            .build();
                    filesService.insertFiles(files, artFile);
                }
            }
        }

        // ImageFile List
        if(imgList != null) {
            for (MultipartFile imgFile : imgList) {

                if (!imgFile.isEmpty()) {

                    files_name = imgFile.getOriginalFilename();		// 파일 이름
                    files_upload = UUID.randomUUID().toString();	// 파일 업로드명

                    // 파일 크기
                    double fileSize = imgFile.getSize()/1024.0;
                    files_size = Math.round(fileSize*10)/10.0 + " KB";
                    if (fileSize >= 1000) {
                        files_size = Math.round(fileSize/1024.0*10)/10.0 + " MB";
                    }

                    // paramMap setting
                    paramMap = new HashMap<String, Object>();
                    paramMap.put("timeline_col", "reply_no");
                    paramMap.put("timeline_col_val", saveReply);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("img")
                            .paramMap(paramMap)
                            .project(project)
                            .member(member)
                            .build();
                    filesService.insertFiles(files, imgFile);
                }
            }
        }

        return saveReply.getRep_no();
    }

    public void updateRep(ReplyUpdateDto replyUpdateDto,
                          List<MultipartFile> fileList,
                          List<MultipartFile> imgList,
                          List<Long> delFileList,
                          UserDetailsImpl userDetails) throws IOException {
        Reply findReply = replyRepository.findById(replyUpdateDto.getRep_no()).get();
        Project parentProject = targetProject(findReply);
        projectService.getProDetailForMember(parentProject.getPro_no(), userDetails.getMember().getMem_id());
        requireOwner(findReply.getMember(), userDetails.getMember().getMem_id());
        findReply.updateReply(replyUpdateDto.getRep_cont());

        if (!parentProject.getPro_no().equals(replyUpdateDto.getPro_no())) {
            throw new java.util.NoSuchElementException("Not Found Reply");
        }
        Project project = parentProject;


        // 삭제할 파일리스트
        if(delFileList != null){
            delFileList.forEach(filesNo -> filesService.deleteReplyFile(
                    filesNo,
                    findReply.getRep_no(),
                    userDetails.getMember().getMem_id()
            ));
        }

        String files_path = uploadFolder;	// 파일 경로
        String files_name = "";
        String files_upload = "";	// 파일 업로드명
        String files_size = "";
        Map paramMap;

        DecimalFormat df = new DecimalFormat("#,###.0");
        DecimalFormat df1 = new DecimalFormat("#,###");

        // 첨부파일 List
        if(fileList != null) {
            for (MultipartFile artFile : fileList) {

                if (!artFile.isEmpty()) {

                    files_name = artFile.getOriginalFilename();		// 파일 이름
                    files_upload = UUID.randomUUID().toString();	// 파일 업로드명

                    // 파일 크기
                    double fileSize = artFile.getSize();
                    files_size = df1.format(fileSize) + " byte";

                    if (Math.round(fileSize*10)/10 >= 1024) {
                        fileSize = fileSize/1024;
                        files_size = df.format(fileSize) + " KB";
                    }
                    if (Math.round(fileSize*10)/10 >= 1024) {
                        files_size = df.format(fileSize/1024) + " MB";
                    }

                    // paramMap setting
                    paramMap = new HashMap<String, Object>();
                    paramMap.put("timeline_col", "reply_no");
                    paramMap.put("timeline_col_val", findReply);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("file")
                            .paramMap(paramMap)
                            .project(project)
                            .member(findReply.getMember())
                            .build();
                    filesService.insertFiles(files, artFile);
                }
            }
        }

        // ImageFile List
        if(imgList != null) {
            for (MultipartFile imgFile : imgList) {

                if (!imgFile.isEmpty()) {

                    files_name = imgFile.getOriginalFilename();		// 파일 이름
                    files_upload = UUID.randomUUID().toString();	// 파일 업로드명

                    // 파일 크기
                    double fileSize = imgFile.getSize()/1024.0;
                    files_size = Math.round(fileSize*10)/10.0 + " KB";
                    if (fileSize >= 1000) {
                        files_size = Math.round(fileSize/1024.0*10)/10.0 + " MB";
                    }

                    // paramMap setting
                    paramMap = new HashMap<String, Object>();
                    paramMap.put("timeline_col", "reply_no");
                    paramMap.put("timeline_col_val", findReply);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("img")
                            .paramMap(paramMap)
                            .project(project)
                            .member(findReply.getMember())
                            .build();
                    filesService.insertFiles(files, imgFile);
                }
            }
        }
    }

    private void requireOwner(Member owner, String actorMemberId) {
        if (owner == null || !owner.getMem_id().equals(actorMemberId)) {
            throw new AccessDeniedException("작성자만 댓글을 변경할 수 있습니다.");
        }
    }

    public void deleteRep(Long rep_no, String actorMemberId) {
        Reply reply = replyRepository.findById(rep_no).get();
        projectService.getProDetailForMember(targetProject(reply).getPro_no(), actorMemberId);
        requireOwner(reply.getMember(), actorMemberId);
        reply.deleteReply();
    }

    private Project targetProject(TimeLine timeline) {
        if (timeline.getBasic() != null) return timeline.getBasic().getProject();
        if (timeline.getTask() != null) return timeline.getTask().getProject();
        if (timeline.getSchedule() != null) return timeline.getSchedule().getProject();
        if (timeline.getTodo() != null) return timeline.getTodo().getProject();
        if (timeline.getVote() != null) return timeline.getVote().getProject();
        throw new java.util.NoSuchElementException("Not Found Timeline");
    }

    private Project targetProject(Reply reply) {
        TimeLine timeline = new TimeLine();
        timeline.setBasic(reply.getBasic());
        timeline.setTask(reply.getTask());
        timeline.setSchedule(reply.getSchedule());
        timeline.setTodo(reply.getTodo());
        timeline.setVote(reply.getVote());
        return targetProject(timeline);
    }

//    public List<TimeLine> getRepList() {}

}
