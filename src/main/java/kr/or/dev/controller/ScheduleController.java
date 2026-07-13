package kr.or.dev.controller;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.timeline.schedule.ScheduleInsertDto;
import kr.or.dev.dto.timeline.schedule.ScheduleUpdateDto;
import kr.or.dev.dto.timeline.schedule.CalendarScheduleDto;
import kr.or.dev.dto.timeline.schedule.ScheduleNotificationDto;
import kr.or.dev.entity.Format;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.timeline.schedule.Schedule;
import kr.or.dev.service.ProjectService;
import kr.or.dev.service.ScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.text.ParseException;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
@RequestMapping("/schd")
public class ScheduleController {

    private final ScheduleService scheduleService;

    private final ProjectService projectService;

    @PostMapping("/insert")
    public String insertSchedule(ScheduleInsertDto scheduleInsertDto,
                                 @RequestParam("alert_time") String alert_time,
                                 @RequestParam("datetime") String datetime,
                                 @AuthenticationPrincipal UserDetailsImpl userDetails,
                                 Model model) throws ParseException {

        scheduleService.insertSchd(scheduleInsertDto, alert_time, datetime, userDetails);

        model.addAttribute("message", "글이 등록되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + scheduleInsertDto.getPro_no());

        return "alertMessage";
    }

    @PostMapping("/update")
    public String updateSchedule(ScheduleUpdateDto scheduleUpdateDto,
                                 @RequestParam("alert_time") String alert_time,
                                 @RequestParam("datetime") String datetime,
                                 @RequestParam("defaultDate") String defaultDate,
                                 @AuthenticationPrincipal UserDetailsImpl userDetails,
                                 Model model) throws ParseException {

        scheduleService.updateSchd(scheduleUpdateDto, alert_time, datetime, defaultDate, userDetails);

        model.addAttribute("message", "글이 수정되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + scheduleUpdateDto.getPro_no());

        return "alertMessage";
    }

    @PostMapping("/delete")
    public String deleteSchedule(@RequestParam("timeline_no") Long schd_no,
                                 @AuthenticationPrincipal UserDetailsImpl userDetails,
                                 Model model) {

        Schedule schedule = scheduleService.getSchdDetailForMember(schd_no, authenticatedMemberId(userDetails));
        Long pro_no = schedule.getProject().getPro_no();

        scheduleService.deleteSchd(schd_no, authenticatedMemberId(userDetails));

        model.addAttribute("message", "글이 삭제되었습니다.");
        model.addAttribute("searchUrl", "/pro/detail/" + pro_no);

        return "alertMessage";

    }

    @PostMapping("/fix")
    public String basicFix(@RequestParam("timeline_no") Long schd_no,
                           @RequestParam("fix_chk") String schd_fix_chk,
                           @AuthenticationPrincipal UserDetailsImpl userDetails,
                           Model model) {

        Schedule schedule = scheduleService.getSchdDetailForMember(schd_no, authenticatedMemberId(userDetails));
        scheduleService.fixChkSchd(schd_no, schd_fix_chk, authenticatedMemberId(userDetails));


        if(schd_fix_chk.equalsIgnoreCase("y")){
            model.addAttribute("message", "상단고정 되었습니다.");
        }else {
            model.addAttribute("message", "상단고정 해제 되었습니다.");
        }
        model.addAttribute("searchUrl", "/pro/detail/" + schedule.getProject().getPro_no());

        return "alertMessage";

    }

    @GetMapping("/callCalendar")
    public String callCalendar() {

        return "fullCalendar";
    }

    @PostMapping("/callCalendar2")
    @ResponseBody
    public ResponseEntity<Map<String, List<CalendarScheduleDto>>> scheduleParser(
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        List<CalendarScheduleDto> schedules = scheduleService.getCalendarForMember(authenticatedMemberId(userDetails));
        return ResponseEntity.ok(Map.of("mySchedule", schedules, "invitedSchd", List.of()));

    }

    @GetMapping("/callSchd")
    public String callCalendarById_no(@RequestParam("pro_no") Long pro_no,
                                      @AuthenticationPrincipal UserDetailsImpl userDetails,
                                      Model model) {

        Project project = projectService.getProDetailForMember(pro_no, authenticatedMemberId(userDetails));

        model.addAttribute("project", project);
        return "proFullCalendar";
    }

    @PostMapping("/callSchd2")
    @ResponseBody
    public ResponseEntity<Map<String, List<CalendarScheduleDto>>> projectScheduleParser(
            @RequestParam("pro_no") Long pro_no,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        List<CalendarScheduleDto> schedules = scheduleService.getProjectCalendarForMember(
                pro_no, authenticatedMemberId(userDetails));
        return ResponseEntity.ok(Map.of("mySchedule", schedules, "invitedSchd", List.of()));
    }

    @GetMapping("/dbcheck")
    @ResponseBody
    public ResponseEntity<List<ScheduleNotificationDto>> alimAjax(
            @AuthenticationPrincipal UserDetailsImpl userDetails) throws ParseException {
        String notificationFormatter = Format.notificationFormatter(Format.timeFormat(new Date()), 0);
        return ResponseEntity.ok(scheduleService.getCurrentNotifications(
                authenticatedMemberId(userDetails), notificationFormatter));
    }

    private String authenticatedMemberId(UserDetailsImpl userDetails) {
        return userDetails.getMember().getMem_id();
    }
}
