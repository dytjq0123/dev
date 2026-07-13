package kr.or.dev.service;

import kr.or.dev.config.auth.UserDetailsImpl;
import kr.or.dev.dto.timeline.schedule.ScheduleInsertDto;
import kr.or.dev.dto.timeline.schedule.CalendarScheduleDto;
import kr.or.dev.dto.timeline.schedule.ScheduleNotificationDto;
import kr.or.dev.dto.timeline.schedule.ScheduleUpdateDto;
import kr.or.dev.entity.Format;
import kr.or.dev.entity.group.project.Project;
import kr.or.dev.entity.member.Member;
import kr.or.dev.entity.timeline.TimeLine;
import kr.or.dev.entity.timeline.schedule.Schedule;
import kr.or.dev.repository.MemberRepository;
import kr.or.dev.repository.ProjectRepository;
import kr.or.dev.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
@RequiredArgsConstructor
public class ScheduleService {

    private final ScheduleRepository scheduleRepository;


    private final MemberRepository memberRepository;

    private final ProjectRepository projectRepository;

    public long insertSchd(ScheduleInsertDto scheduleInsertDto,
                          String alert_time,
                          String datetime,
                          UserDetailsImpl userDetails) throws ParseException {

        Member member = memberRepository.findByMemId(userDetails.getMember().getMem_id())
                .orElseThrow(this::memberNotFound);

        Project project = requireVisibleProject(scheduleInsertDto.getPro_no(), member.getMem_id());

        // 날짜 datetime
        String[] time = datetime.split("   -   ");

        // 알람 울릴시간(Format class의 메서드를 이용, 시작날짜로부터 계산해서 알림날짜를 추출)
        String notificationTimer = "";
        if(!alert_time.equals("0")){
            notificationTimer = Format.notificationFormatter(time[0],-Integer.parseInt(alert_time));
        } else if(alert_time.equals("0")){
            notificationTimer = time[0];
        }

        Schedule saveSchd = scheduleRepository.save(Schedule.builder()
                .schd_start_time(time[0])
                .schd_end_time(time[1])
                .schd_alarm(notificationTimer)
                .schd_lat(scheduleInsertDto.getSchd_lat())
                .schd_lon(scheduleInsertDto.getSchd_lon())
                .schd_loc(scheduleInsertDto.getSchd_loc())
                .schd_memo(scheduleInsertDto.getSchd_memo())
                .schd_title(scheduleInsertDto.getSchd_title())
                .project(project)
                .member(member)
                .build());

        return saveSchd.getSchd_no();
    }

    public void updateSchd(ScheduleUpdateDto scheduleUpdateDto,
                           String alert_time,
                           String datetime,
                           String defaultDate,
                           UserDetailsImpl userDetails) throws ParseException {

        if(datetime == null || datetime.equals("")){
            datetime = defaultDate;
        }
        // 날짜 datetime
        String[] time = datetime.split("   -   ");  //2018-01-22 10:22   - 2018-01-22 12:22
        // 알람 울릴시간(Format class의 메서드를 이용, 시작날짜로부터 계산해서 알림날짜를 추출)
        String notificationTimer = Format.notificationFormatter(time[0],-Integer.parseInt(alert_time));

        Schedule findSchedule = requireScheduleAuthor(scheduleUpdateDto.getSchd_no(), userDetails.getMember().getMem_id());

        findSchedule.updateSchedule(scheduleUpdateDto.getSchd_title()
                ,scheduleUpdateDto.getSchd_loc()
                ,scheduleUpdateDto.getSchd_memo()
                ,notificationTimer
                ,time[0]
                ,time[1]
                ,scheduleUpdateDto.getSchd_lat()
                ,scheduleUpdateDto.getSchd_lon());

    }

    public void deleteSchd(Long schd_no, String actorMemberId) {
        Schedule findSchedule = requireScheduleAuthor(schd_no, actorMemberId);

        findSchedule.deleteSchedule();
    }

    @Transactional(readOnly = true)
    public Schedule getSchdDetailForMember(Long schdNo, String actorMemberId) {
        Schedule schedule = requireActiveSchedule(schdNo);
        requireVisibleProject(schedule.getProject().getPro_no(), actorMemberId);
        return schedule;
    }

    public void fixChkSchd(Long schd_no, String schd_fix_chk, String actorMemberId) {
        Schedule findSchedule = requireActiveSchedule(schd_no);
        Project project = requireVisibleProject(findSchedule.getProject().getPro_no(), actorMemberId);
        if (!project.isOwnedBy(actorMemberId)) {
            throw new AccessDeniedException("프로젝트 소유자만 일정을 고정할 수 있습니다.");
        }
        findSchedule.fixChkSchd(schd_fix_chk);
    }

    @Transactional(readOnly = true)
    public List<CalendarScheduleDto> getCalendarForMember(String actorMemberId) {
        memberRepository.findByMemId(actorMemberId).orElseThrow(this::memberNotFound);
        return scheduleRepository.findActiveCalendarByMemberId(actorMemberId).stream()
                .map(CalendarScheduleDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CalendarScheduleDto> getProjectCalendarForMember(Long projectNo, String actorMemberId) {
        requireVisibleProject(projectNo, actorMemberId);
        return scheduleRepository.findActiveCalendarByProjectAndMemberId(projectNo, actorMemberId).stream()
                .map(CalendarScheduleDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ScheduleNotificationDto> getCurrentNotifications(String actorMemberId, String alarm) {
        memberRepository.findByMemId(actorMemberId).orElseThrow(this::memberNotFound);
        return scheduleRepository.findActiveNotifications(actorMemberId, alarm).stream()
                .map(ScheduleNotificationDto::from)
                .toList();
    }

//    public List<TimeLine> getSchdCollList(Long mem_no) {
//        Member member = memberRepository.findById(mem_no).get();
//
//        List<TimeLine> resultList = new ArrayList<>();
//
//        member.getCollectionList().forEach(collection -> {
//            TimeLine newTl = new TimeLine();
//            newTl.setSchedule(collection.getSchedule());
//            newTl.setMember(collection.getSchedule().getMember());
//            newTl.setFix_chk(collection.getSchedule().getSchd_fix_chk());
//            newTl.setReplyList(collection.getSchedule().getReplyList());
//            resultList.add(newTl);
//        });
//
//        return resultList;
//
//    }

    public List<TimeLine> getSchdProList(Long pro_no, Member member) {
        List<TimeLine> resultList = new ArrayList<>();

        Project project = projectRepository.findById(pro_no).get();

        project.getScheduleList().forEach(schedule -> {
            if(schedule.getSchd_del_chk().equals("n")){
                TimeLine newTl = new TimeLine();
                newTl.setSchedule(schedule);
                newTl.setMember(schedule.getMember());
                newTl.setFix_chk(schedule.getSchd_fix_chk());
                String minute = "";
                try {
                    minute = Format.dateCal(schedule.getSchd_start_time(), schedule.getSchd_alarm());
                } catch (ParseException e) {
                    e.printStackTrace();
                }
                schedule.setMinute(minute);

                schedule.getReplyList().forEach(reply -> {
                    if(reply.getRep_del_chk().equals("n")){
                        newTl.addReplyList(reply);
                    }
                });
                newTl.setTime(schedule.getCreateDate());
                if(member.getCollection() != null){
                    if(member.getCollection().getScheduleList().contains(schedule)){
                        newTl.setColl_chk(1);
                    }
                }
                resultList.add(newTl);
            }
        });

        return resultList;
    }

    private Schedule requireScheduleAuthor(Long scheduleNo, String actorMemberId) {
        Schedule schedule = requireActiveSchedule(scheduleNo);
        requireVisibleProject(schedule.getProject().getPro_no(), actorMemberId);
        if (!schedule.getMember().getMem_id().equals(actorMemberId)) {
            throw new AccessDeniedException("일정 작성자만 이 작업을 수행할 수 있습니다.");
        }
        return schedule;
    }

    private Schedule requireActiveSchedule(Long scheduleNo) {
        Schedule schedule = scheduleRepository.findById(scheduleNo).orElseThrow(this::scheduleNotFound);
        if ("y".equalsIgnoreCase(schedule.getSchd_del_chk())) {
            throw scheduleNotFound();
        }
        return schedule;
    }

    private Project requireVisibleProject(Long projectNo, String actorMemberId) {
        Project project = projectRepository.findWithMembersById(projectNo).orElseThrow(this::projectNotFound);
        if ("y".equalsIgnoreCase(project.getPro_del_chk())
                || (!project.isOwnedBy(actorMemberId) && !project.hasMember(actorMemberId))) {
            throw projectNotFound();
        }
        return project;
    }

    private NoSuchElementException scheduleNotFound() {
        return new NoSuchElementException("Not Found Schedule");
    }

    private NoSuchElementException projectNotFound() {
        return new NoSuchElementException("Not Found Project");
    }

    private NoSuchElementException memberNotFound() {
        return new NoSuchElementException("Not Found Member");
    }






}
