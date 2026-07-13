$(function(){
			var msg = $(".alert-msg").val();
			var className = $(".alert-className").val();

			if(msg.length != 0){
				alertCustom(msg, className);
			}
		});


$(function(){

		// 프로젝트 타이틀 길이에 따라 위치 다르게 적용하기
		$(".pro-click").each(function(){
			var height = $(this).height();
			var result = -(height / 2) + 10;
			$(this).css("margin-top", result+"px");
		});

		// project import check(main page)
		$(".check-import").on("click", function(){
			if($(this).find("i").hasClass("color-gray-l")){
				$(this).find("i").removeClass("color-gray-l");
				$(this).find("i").addClass("color-yellow");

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
				$(this).find("i").removeClass("color-yellow");
				$(this).find("i").addClass("color-gray-l");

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

		// pro-click 클릭이벤트
		$(".pro-click").click(function(){
			var pro_no = $(this).siblings(".check-import").data("prono");
			$("#prono").val(pro_no);
			$("#detailFom").submit();
		});

		// pro-click-mem 클릭이벤트
		$(".pro-click-mem").click(function(){
			var item = $(this);
			var proClick = item.siblings(".pro-tit-box").children(".pro-click");
			proClick.click();
		});

	});
