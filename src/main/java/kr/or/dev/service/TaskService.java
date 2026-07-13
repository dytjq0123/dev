package kr.or.dev.service;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.timeline.task.TaskInsertDto;
import kr.or.dev.dto.timeline.task.TaskUpdateDto;
import kr.or.dev.entity.files.Files;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.task.Task;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.text.DecimalFormat;
import java.util.*;

@Service
@Transactional
@RequiredArgsConstructor
public class TaskService {

    private static final Set<String> TASK_STATES = Set.of("요청", "진행", "피드백", "완료", "보류");

    private final TaskRepository taskRepository;

    private final ProjectRepository projectRepository;

    private final MemberRepository memberRepository;

    private final FilesService filesService;

    private final ProjectService projectService;

    @Value("${uploadFile.path}")
    private String uploadFolder;

    public long insertTask(TaskInsertDto taskInsertDto,
                           List<String> tu_emailList,
                           List<MultipartFile> fileList,
                           List<MultipartFile> imgList,
                           UserDetailsImpl userDetails) throws IOException {

        Member member = userDetails.getMember();
        Project project = projectService.getProDetailForMember(taskInsertDto.getPro_no(), member.getMem_id());
        validateTaskValues(taskInsertDto.getTask_state(), taskInsertDto.getTask_rate());

        String task_start_date = taskInsertDto.getTask_start_date();
        String task_end_date = taskInsertDto.getTask_end_date();

        if(!task_start_date.isEmpty()){
            task_start_date = task_start_date.substring(0,10);
        }

        if(!task_end_date.isEmpty()){
            task_end_date = task_end_date.substring(0,10);
        }

        Task saveTask = taskRepository.save(Task.builder()
                .task_title(taskInsertDto.getTask_title())
                .task_state(taskInsertDto.getTask_state())
                .task_start_date(task_start_date)
                .task_end_date(task_end_date)
                .task_rate(taskInsertDto.getTask_rate())
                .task_priority(taskInsertDto.getTask_priority())
                .task_cont(taskInsertDto.getTask_cont())
                .project(project)
                .member(member)
                .build());

        if(tu_emailList != null){
            tu_emailList.forEach(mem -> {
                Member member1 = requireProjectMember(project, mem);
                saveTask.addTaskMember(member1);
            });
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
                    paramMap.put("timeline_col", "task_no");
                    paramMap.put("timeline_col_val", saveTask);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("file")
                            .paramMap(paramMap)
                            .project(saveTask.getProject())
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
                    paramMap.put("timeline_col", "task_no");
                    paramMap.put("timeline_col_val", saveTask);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("img")
                            .paramMap(paramMap)
                            .project(saveTask.getProject())
                            .member(member)
                            .build();
                    filesService.insertFiles(files, imgFile);
                }
            }
        }

        return saveTask.getTask_no();

    }

    public void updateTask(TaskUpdateDto taskUpdateDto,
                           List<String> tu_emailList,
                           List<MultipartFile> fileList,
                           List<MultipartFile> imgList,
                           List<Long> delFileList,
                           List<Long> delTuList,
                           String actorMemberId) throws IOException {

        Task findTask = requireVisibleTask(taskUpdateDto.getTask_no(), actorMemberId);
        requireAuthor(findTask, actorMemberId);
        if (!findTask.getProject().getPro_no().equals(taskUpdateDto.getPro_no())) {
            throw taskNotFound();
        }
        validateTaskValues(taskUpdateDto.getTask_state(), taskUpdateDto.getTask_rate());

        findTask.updateTask(taskUpdateDto.getTask_title(),
                taskUpdateDto.getTask_state(),
                taskUpdateDto.getTask_cont(),
                taskUpdateDto.getTask_start_date(),
                taskUpdateDto.getTask_end_date(),
                taskUpdateDto.getTask_rate(),
                taskUpdateDto.getTask_priority());

        if(delTuList != null){
            delTuList.forEach(delMember -> {
                Member member = findTask.getMemberList().stream()
                        .filter(candidate -> candidate.getMem_no().equals(delMember))
                        .findFirst().orElseThrow(this::taskNotFound);
                findTask.removeTaskMember(member);
            });
        }

        if(tu_emailList != null){
            tu_emailList.forEach(member -> {
                Member addMember = requireProjectMember(findTask.getProject(), member);
                findTask.addTaskMember(addMember);
            });
        }

        // 삭제할 파일리스트
        if(delFileList != null){
            delFileList.forEach(filesNo -> filesService.deleteTaskFile(filesNo, findTask.getTask_no(), actorMemberId));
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
                    paramMap.put("timeline_col", "task_no");
                    paramMap.put("timeline_col_val", findTask);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("file")
                            .paramMap(paramMap)
                            .project(findTask.getProject())
                            .member(findTask.getMember())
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
                    paramMap.put("timeline_col", "task_no");
                    paramMap.put("timeline_col_val", findTask);

                    Files files = Files.builder()
                            .files_name(files_name)
                            .files_path(files_path)
                            .files_upload(files_upload)
                            .files_size(files_size)
                            .files_kind("img")
                            .paramMap(paramMap)
                            .project(findTask.getProject())
                            .member(findTask.getMember())
                            .build();
                    filesService.insertFiles(files, imgFile);
                }
            }
        }
    }

    private void requireAuthor(Task task, String actorMemberId) {
        if (!task.getMember().getMem_id().equals(actorMemberId)) {
            throw new AccessDeniedException("업무 작성자만 이 작업을 수행할 수 있습니다.");
        }
    }

    public Task deleteTask(Long task_no, String actorMemberId) {
        Task task = requireVisibleTask(task_no, actorMemberId);
        requireAuthor(task, actorMemberId);
        task.deleteTask();
        return task;
    }

    public List<TimeLine> getTaskProList(Long pro_no, Member member) {
        List<TimeLine> resultList = new ArrayList<>();

        Project project = projectRepository.findById(pro_no).get();

        project.getTaskList().forEach(task -> {
            if(task.getTask_del_chk().equals("n")){
                TimeLine newTl = new TimeLine();
                newTl.setTask(task);
                newTl.setMember(task.getMember());
                newTl.setFilesList(task.getFilesList());
                newTl.setFix_chk(task.getTask_fix_chk());

                task.getReplyList().forEach(reply -> {
                    if(reply.getRep_del_chk().equals("n")){
                        newTl.addReplyList(reply);
                    }
                });
                newTl.setTime(task.getCreateDate());
                if(member.getCollection() != null){
                    if(member.getCollection().getTaskList().contains(task)){
                        newTl.setColl_chk(1);
                    }
                }
                resultList.add(newTl);
            }
        });

        return resultList;
    }

    public Task getTaskDetailForMember(Long taskNo, String actorMemberId) {
        return requireVisibleTask(taskNo, actorMemberId);
    }

    public List<TimeLine> getMyTaskList(Long mem_no) {
        List<TimeLine> resultList = new ArrayList<>();

        Member member = memberRepository.findById(mem_no).get();

        member.getTaskList().forEach(task -> {
            TimeLine newTl = new TimeLine();
            newTl.setTask(task);
            newTl.setMember(task.getMember());
            newTl.setFilesList(task.getFilesList());
            newTl.setFix_chk(task.getTask_fix_chk());
            newTl.setReplyList(task.getReplyList());
            resultList.add(newTl);
        });

        return resultList;
    }

    public List<Project> allTask(Long mem_no) {
        Member member = memberRepository.findById(mem_no).get();

        return member.getProjectList();
    }

//    public List<TimeLine> getTaskCollList(Long mem_no) {
//        Member member = memberRepository.findById(mem_no).get();
//
//        List<TimeLine> resultList = new ArrayList<>();
//
//        member.getCollectionList().forEach(collection -> {
//            TimeLine newTl = new TimeLine();
//            newTl.setTask(collection.getTask());
//            newTl.setMember(collection.getTask().getMember());
//            newTl.setFilesList(collection.getTask().getFilesList());
//            newTl.setFix_chk(collection.getTask().getTask_fix_chk());
//            newTl.setReplyList(collection.getTask().getReplyList());
//            resultList.add(newTl);
//        });
//
//        return resultList;
//
//    }

    public List<Task> findVisibleForMember(String actorMemberId) {
        return taskRepository.findVisibleForMember(actorMemberId);
    }

    public List<Task> findVisibleForProject(Long projectNo, String actorMemberId) {
        projectService.getProDetailForMember(projectNo, actorMemberId);
        return taskRepository.findVisibleByProjectId(projectNo);
    }

    public Task updateState(Long task_no, String task_state, String actorMemberId) {
        Task task = requireVisibleTask(task_no, actorMemberId);
        requireTaskProgressActor(task, actorMemberId);
        validateTaskState(task_state);
        task.updateState(task_state);
        return task;
    }

    public Task updateRate(Long task_no, int task_rate, String actorMemberId) {
        Task task = requireVisibleTask(task_no, actorMemberId);
        requireTaskProgressActor(task, actorMemberId);
        validateRate(task_rate);
        task.updateRate(task_rate);
        return task;
    }

    public Task fixChkTask(Long task_no, String task_fix_chk, String actorMemberId) {
        Task task = requireVisibleTask(task_no, actorMemberId);
        if (!task.getProject().isOwnedBy(actorMemberId)) {
            throw new AccessDeniedException("프로젝트 소유자만 업무를 고정할 수 있습니다.");
        }
        validateYesNo(task_fix_chk, "업무 고정 상태");
        task.fixChkTask(task_fix_chk);
        return task;
    }

    private Task requireVisibleTask(Long taskNo, String actorMemberId) {
        Task task = taskRepository.findById(taskNo).orElseThrow(this::taskNotFound);
        if (!"n".equals(task.getTask_del_chk())) {
            throw taskNotFound();
        }
        projectService.getProDetailForMember(task.getProject().getPro_no(), actorMemberId);
        return task;
    }

    private void requireTaskProgressActor(Task task, String actorMemberId) {
        boolean assigned = task.getMemberList().stream()
                .anyMatch(member -> member.getMem_id().equals(actorMemberId));
        if (!task.getMember().getMem_id().equals(actorMemberId)
                && !assigned
                && !task.getProject().isOwnedBy(actorMemberId)) {
            throw new AccessDeniedException("업무 작성자, 담당자 또는 프로젝트 소유자만 변경할 수 있습니다.");
        }
    }

    private Member requireProjectMember(Project project, String memberId) {
        if (!project.isOwnedBy(memberId) && !project.hasMember(memberId)) {
            throw taskNotFound();
        }
        return memberRepository.findByMemId(memberId).orElseThrow(this::taskNotFound);
    }

    private void validateTaskValues(String taskState, int taskRate) {
        validateTaskState(taskState);
        validateRate(taskRate);
    }

    private void validateTaskState(String taskState) {
        if (!TASK_STATES.contains(taskState)) {
            throw new IllegalArgumentException("올바르지 않은 업무 상태입니다.");
        }
    }

    private void validateRate(int rate) {
        if (rate < 0 || rate > 100) {
            throw new IllegalArgumentException("진척도는 0부터 100 사이여야 합니다.");
        }
    }

    private void validateYesNo(String value, String fieldName) {
        if (!"y".equals(value) && !"n".equals(value)) {
            throw new IllegalArgumentException(fieldName + " 값이 올바르지 않습니다.");
        }
    }

    private NoSuchElementException taskNotFound() {
        return new NoSuchElementException("Not Found Task");
    }


}
