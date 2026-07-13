$(function() {
    // 중요프로젝트 체크(icon click)
    $(".pro-tit > i").on("click", function(){
        if($(this).hasClass("color-gray-l")){
            $(this).removeClass("color-gray-l");
            $(this).addClass("color-yellow");

            var pro_no = $(this).data("prono");

            $.ajax({

                url : "/imp/insert",
                method : "post",
                data : {pro_no:pro_no},
                dataType : "json",
                success : function(data){
                    if(data==1){
                        alertCustom("변경되었습니다.", "alert-warning");
                    }
                }
            });

        } else {
            $(this).removeClass("color-yellow");
            $(this).addClass("color-gray-l");

            var pro_no = $(this).data("prono");

            $.ajax({

                url : "/imp/delete",
                method : "post",
                data : {pro_no:pro_no},
                dataType : "json",
                success : function(data){
                    if(data==1){
                        alertCustom("변경되었습니다.", "alert-warning");
                    }
                }
            });
        }
    });

    // check color : 현재 프로젝트 색상과 같은 색상리스트를 찾아 체크표시
    var backColor = $("#proTitle").attr("class").split(' ').pop(); // 현재 적용된 색상명(클래스명)
    $(".edit-color-box").find("div").each(function(i, e){
        var selectColor = $(this).attr("class").split(' ').pop();

        if(backColor == selectColor) {
            $(this).addClass("select-color");
        }
    });

    // 다른 색상을 선택했을 때 색상바꾸기
    $(".edit-color-box").find("div").on("click", function(){
        var changeColor = $(this).attr("class").split(' ').pop();
        var pro_no = $("#pro_no").val();
        var selectedColor = $(this);

        $.ajax({

            url : "/pro/colorUpdate",
            method : "post",
            data : {pro_no:pro_no, pro_color:changeColor},
            dataType : "json",
            success : function(data){
                if(data > 0){
                    $("#proTitle").removeClass(backColor);
                    $("#proTitle").addClass(changeColor);
                    backColor = changeColor;
                    selectedColor.addClass("select-color");
                    $(".edit-color-box").find("div").not(selectedColor).removeClass("select-color");
                    alertCustom("변경되었습니다.", "alert-warning");
                }
            },
            error : function(){
                alertCustom("프로젝트 색상을 변경할 권한이 없습니다.", "alert-danger");
            }
        });

    });

});

// 프로젝트 보관함 popup
function boxProEdit(){
// 				$(".proFolderEdit-form #pro_no").val("${proVo.pro_no}");
    layer_popup("#proFolderEdit");
}

// 프로젝트 수정 popup
function proUpdate(){
    layer_popup("#editProject");
}

// 프로젝트 나가기 popup
function deleteProUser(){
    layer_popup("#deleteProUser");
}

// 프로젝트 삭제 popup
function deletePro(){
    layer_popup("#deletePro");
}


// 탭메뉴 설정 : 탭메뉴(li)에 설정된 data-id 값과 같은 id값을 가진 content box 노출
$("ul.tabs li").on("click", function(){
    var tab_id = $(this).attr("data-id");
    $("ul.tabs li").removeClass("active");
    $(".tabs-content").removeClass("active");

    $(this).addClass("active");
    $("#"+tab_id).addClass("active");
});

    if($(".fix-article-box").children().length != 0){
        $(".top-fixed-article").fadeIn();
    } else {
        $(".top-fixed-article").hide();
    }

// article img slide
var swiper = new Swiper('.swiper-container-img', {
    slidesPerView: 1,
    spaceBetween: 20,
    slidesPerGroup: 1,
    loop: false,
    loopFillGroupWithBlank: true,
    navigation: {
        nextEl: '.swiper-button-next',
        prevEl: '.swiper-button-prev',
    },
});

// task 상태 수정 팝업
function fn_editTaskState(el){

    var item = $(el);
    var stateList = item.parent('.task-state-list');
    var layerPopCon = $("#editTaskState");

    // task_no & task_state
    var task_no = stateList.siblings(".edit-confirm").data("taskno");
    var task_state = item.children().val();

    // 값 이동
    layerPopCon.children('form').children("input[name=task_no]").val(task_no);
    layerPopCon.children('form').children("input[name=task_state]").val(task_state);

    layer_popup(layerPopCon);

}

// task 진척도 수정
function fn_timeProgressSelect(el){
    var item = $(el);
    var task_rate = item.children('span').text();
    var task_no = item.siblings('input').data("taskno");

    $(".edit-rate-form").children("input[name=task_no]").val(task_no);
    $(".edit-rate-form").children("input[name=task_rate]").val(task_rate);

    $(".edit-rate-form").submit();
}

$(function(){

    // 상단 고정 버튼 클릭시
    $(".pick-check-btn").click(function(){

        // layer pop up show
        var $href = $(this).attr('href');
        layer_popup($href);

        // layer pop text show & hide
        var item = $(this);
        var icon = item.children();
        var layerWrap = $($href);

        var timeline_col = $(this).parents(".timeline-box").children(".col-no").data("col");
        var timeline_no = $(this).parents(".timeline-box").children(".col-no").data("no");

        // 고정되어있는 글
        if(item.hasClass('fixed')){
            var fixedCon = item.parent().parent().parent().parent();
            var fixedTop = fixedCon.siblings(".article-fix-top");
            var colNo = fixedTop.children().children(".col-no");

            timeline_col = colNo.data("col");
            timeline_no = colNo.data("no");
        }

        $(".fix-form .timeline_col").val(timeline_col);
        $(".fix-form .timeline_no").val(timeline_no);

        if(icon.hasClass('pick-active')){		// 고정되어있음
            layerWrap.find('p.fix-n').hide();
            layerWrap.find('p.fix-y').show();	// 해제
        } else {
            layerWrap.find('p.fix-y').hide();
            layerWrap.find('p.fix-n').show();	// 고정
        }
    });

    // 담아두기 버튼 이벤트
    $(".coll-btn").click(function(){

        var item = $(this);
        var coll_no = item.data("collno");
        var timeline_col = $(this).parents(".timeline-box").children(".col-no").data("col");
        var timeline_no = $(this).parents(".timeline-box").children(".col-no").data("no");

        if(item.hasClass('default-color')){		// 취소

            $.ajax({
                url : "/coll/delete",
                method : "post",
                data : {timeline_col:timeline_col, timeline_no:timeline_no},
                dataType : "json",
                success : function(){

                }
            });

        }else{									// 등록

            $.ajax({
                url : "/coll/insert",
                method : "post",
                data : {timeline_col:timeline_col, timeline_no:timeline_no},
                dataType : "json",
                success : function(data){
                    item.data("collno", data);
                }
            });
        }

        fn_likeChange(item);
    });

    // 타임라인 글 삭제 이벤트
    $(".timeline-delete-btn").click(function(){

        var timeline_col = $(this).parents(".timeline-box").children(".col-no").data("col");
        var timeline_no = $(this).parents(".timeline-box").children(".col-no").data("no");

        $("#deleteTimeLine .timeline_col").val(timeline_col);
        $("#deleteTimeLine .timeline_no").val(timeline_no);

        // layer pop up show
        layer_popup("#deleteTimeLine");
    });

    // 댓글 삭제 이벤트
    $(".reply-delete").click(function(){
        var item = $(this);
        var commentListBox = item.parent().parent().parent().parent();
        var rep_no = commentListBox.data("repno");

        $("#deleteTimeLine .timeline_col").val("rep_no");
        $("#deleteTimeLine .timeline_no").val(rep_no);

        // layer pop up show
        layer_popup("#deleteTimeLine");

    });

    // 첨부파일 이미지 바꾸기
    $(".upload-file-info").each(function(i, e){
        var iconTag = $(this).find("i.dis-inblock");
        var dataName = iconTag.attr("data-name");
        fileExCheck(iconTag);
    });

    // '할 일' 항목 개수에 따라 각 항목 % 정하기
    var percent = 0;
    $(".todo-content").each(function(i,e){
        if($(this).children("dl").length == 1) {
            percent = 100;
            $(this).children("dl").find('.todo-percent-txt').html(percent);
        } else if($(this).children("dl").length == 2) {
            percent = 50;
            $(this).children("dl").find('.todo-percent-txt').html(percent);
        } else if($(this).children("dl").length == 3) {
            percent = 33;
            $(this).children("dl").find('.todo-percent-txt').html(percent);
            $(this).children("dl").eq(2).find('.todo-percent-txt').html(percent+1);
        } else if($(this).children("dl").length == 4) {
            percent = 25;
            $(this).children("dl").find('.todo-percent-txt').html(percent);
        } else if($(this).children("dl").length == 5) {
            percent = 20;
            $(this).children("dl").find('.todo-percent-txt').html(percent);
        }
    });

    // '할 일' 완료 % 및 개수, 전체 개수 구하기
    $(".todo-content").each(function(i, e){
        var todoItemLength = $(this).find('dl').length;					// 할일 항목 개수
        var todoItemSuccess = $(this).find('dl[data-chk=y]').length;	// 할일 항목 완료 개수
        var todoPercent = $(this).siblings('.todo-info').find('.todo-percent-cnt');		// 할일 완료 %
        var todoAllCount = $(this).siblings('.todo-info').find('.todo-all-cnt');		// 할일 항목 전체 개수
        var todoFinishCount = $(this).siblings('.todo-info').find('.todo-finish-cnt');	// 할일 항목 완료 개수
        var todoRange = $(this).siblings('.todo-progress-bar').find('.todo-range');		// 할일 % 게이지 바

        todoAllCount.text(todoItemLength);
        todoFinishCount.text(todoItemSuccess);

        var itemPcnt = Math.floor(100 / todoItemLength);
        var successPcnt = itemPcnt * todoItemSuccess;
        todoPercent.html(successPcnt);
        todoRange.css("width", successPcnt+"%");
    });

    // 상단 고정글 항목 우측 화살표 아이콘 변경
    var fixTopLink = $(".article-fix-top a");
    fixTopLink.on("click", function(){
        if(!$(this).parent().siblings(".panel-collapse").hasClass("in")){
            fixTopLink.find("i.icon-arrow").removeClass("fa-angle-down");
            fixTopLink.find("i.icon-arrow").addClass("fa-angle-left");
            $(this).find("i.icon-arrow").removeClass("fa-angle-left");
            $(this).find("i.icon-arrow").addClass("fa-angle-down");
        } else {
            $(this).find("i.icon-arrow").removeClass("fa-angle-down");
            $(this).find("i.icon-arrow").addClass("fa-angle-left");
        }
    });

    // 투표 상태바 처리
    $(".time-vote-con").each(function(i, e){
        var voteCount = 0;
        var voteCountResult = $(this).find(".vote-count-result").text();

        voteCount += parseInt(voteCountResult);
        var votePercent = parseInt(voteCountResult);
        var pcntResult = (votePercent / voteCount) * 100;

        $(this).find(".vote-range").css("width", pcntResult + '%');
    });

});
