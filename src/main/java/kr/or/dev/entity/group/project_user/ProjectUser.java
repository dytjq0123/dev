//package kr.or.dev.entity.group.project_user;
//
//import kr.or.dev.entity.BaseTimeEntity;
//import lombok.Getter;
//import lombok.NoArgsConstructor;
//
//import jakarta.persistence.*;
//import java.util.Date;
//
//@Entity
//@Getter
//@NoArgsConstructor
//public class ProjectUser extends BaseTimeEntity {
//
//    @Id
//    @GeneratedValue(strategy = GenerationType.IDENTITY)
//    @Column(name = "pro_user_id")
//    private Long pro_user_no;           // 프로젝트 참여자 번호
//    private int pro_no;					// 프로젝트번호(pk)
//    private String mem_id;				// 참여자ID(pk)
//    private String pro_user_man_chk;	// 관리자유무
//    private Date pro_user_date;			// 참여일
//    private String mem_nick;			// 작성자Nick
//    private String pro_user_color;		// 프로젝트색상
//}
