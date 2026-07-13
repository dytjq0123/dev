package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.timeline.task.TaskInsertDto;
import kr.or.dev.dto.timeline.task.TaskUpdateDto;
import kr.or.dev.entity.timeline.task.Task;
import kr.or.dev.service.TaskService;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.javassist.NotFoundException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Controller
@RequiredArgsConstructor
@RequestMapping("/task")
public class TaskController {

    private final TaskService taskService;

    @GetMapping("taskAll")
    public String taskAllList(@AuthenticationPrincipal UserDetailsImpl userDetails,
                              Model model) {

        List<Task> taskList = taskService.findVisibleForMember(userDetails.getUsername());

        model.addAttribute("taskList", taskList);

        return "taskAll";

    }

    @GetMapping("/proTask")
    public String proTaskList(@RequestParam("pro_no") Long pro_no,
                              @AuthenticationPrincipal UserDetailsImpl userDetails,
                              Model model) {

        model.addAttribute("taskList", taskService.findVisibleForProject(pro_no, userDetails.getUsername()));

        return "taskAll";
    }

    @PostMapping("/insert")
    public String taskInsert(TaskInsertDto taskInsertDto,
                             @RequestParam(value="tu_email", required=false)List<String> tu_emailList,
                             @RequestParam(value="articleFile", required=false) List<MultipartFile> fileList,
                             @RequestParam(value="imageFile", required=false) List<MultipartFile> imgList,
                             @AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) throws IOException {






        taskService.insertTask(taskInsertDto, tu_emailList, fileList, imgList, userDetails);


        model.addAttribute("message", "글이 등록되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + taskInsertDto.getPro_no());

        return "alertMessage";

    }

    @PostMapping("/update")
    public String taskUpdate(TaskUpdateDto taskUpdateDto,
                             @RequestParam(value="tu_email", required=false)List<String> tu_emailList,
                             @RequestParam(value="articleFile", required=false) List<MultipartFile> fileList,
                             @RequestParam(value="imageFile", required=false) List<MultipartFile> imgList,
                             @RequestParam(value="del_files_no", required=false) List<Long> delFileList,
                             @RequestParam(value="del_task_user_no", required=false)List<Long> delTuList,
                             @AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) throws IOException {

        taskService.updateTask(
                taskUpdateDto,
                tu_emailList,
                fileList,
                imgList,
                delFileList,
                delTuList,
                userDetails.getMember().getMem_id()
        );

        model.addAttribute("message", "글이 수정되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + taskUpdateDto.getPro_no());

        return "alertMessage";

    }

    @PostMapping("/state")
    public String taskStateUpdate(@RequestParam("task_no") Long task_no,
                                  @RequestParam("task_state") String task_state,
                                  @AuthenticationPrincipal UserDetailsImpl userDetails,
                                  Model model) {

        Task task = taskService.updateState(task_no, task_state, userDetails.getUsername());

        model.addAttribute("message", "상태값이 변경되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + task.getProject().getPro_no());

        return "alertMessage";


    }

    @PostMapping("/rate")
    public String taskRateUpdate(@RequestParam("task_no") Long task_no,
                                 @RequestParam("task_rate") int task_rate,
                                 @AuthenticationPrincipal UserDetailsImpl userDetails,
                                 Model model) {

        Task task = taskService.updateRate(task_no, task_rate, userDetails.getUsername());

        model.addAttribute("message", "진척도가 변경되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + task.getProject().getPro_no());

        return "alertMessage";
    }

    @PostMapping("/delete")
    public String taskDelete(@RequestParam("timeline_no") Long task_no,
                             @AuthenticationPrincipal UserDetailsImpl userDetails,
                             Model model) throws NotFoundException {
        Task task = taskService.deleteTask(task_no, userDetails.getUsername());
        Long pro_no = task.getProject().getPro_no();

        model.addAttribute("message", "글이 삭제되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + pro_no);

        return "alertMessage";
    }

    @PostMapping("/fix")
    public String taskFix(@RequestParam("timeline_no") long task_no,
                           @RequestParam("fix_chk") String task_fix_chk,
                           @AuthenticationPrincipal UserDetailsImpl userDetails,
                           Model model) {

        Task task = taskService.fixChkTask(task_no, task_fix_chk, userDetails.getUsername());


        if(task_fix_chk.equalsIgnoreCase("y")){
            model.addAttribute("message", "상단고정 되었습니다.");
        }else {
            model.addAttribute("message", "상단고정 해제 되었습니다.");
        }
        model.addAttribute("searchUrl", "/pro/detail/" + task.getProject().getPro_no());

        return "alertMessage";

    }
}
