package kr.or.dev.security;

import kr.or.dev.dto.mapper.TimeLineMapperDto;
import kr.or.dev.entity.member.Member;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class RemovedReactionFeatureTest {

    @Test
    void backendExposesNoReactionMutationMethod() {
        Set<String> memberMethods = Arrays.stream(Member.class.getDeclaredMethods())
                .map(method -> method.getName())
                .collect(Collectors.toSet());

        assertThat(Path.of("src/main/java/kr/or/dev/controller/EmoticonController.java")).doesNotExist();
        assertThat(Path.of("src/main/java/kr/or/dev/service/EmoticonService.java")).doesNotExist();
        assertThat(memberMethods).doesNotContain("setEmoticon", "removeEmoticon");
    }

    @Test
    void projectTimelineContainsNoReactionControlOrUnsafeReactionDomSink() throws Exception {
        String project = Files.readString(Path.of("src/main/resources/templates/project/project.html"));
        String customJs = Files.readString(Path.of("src/main/resources/static/js/flowolf_custom.js"));

        assertThat(project)
                .doesNotContain("/emo/insert", "/emo/delete", "emoticon-box", "emoticon-after-btn", "fn_emoUserPop")
                .doesNotContain("timeLine.emoticonList", "timeLine.emo_user_chk");
        assertThat(customJs)
                .doesNotContain("fn_emoticon", "fn_emoResultBtn")
                .doesNotContain("emoticonAfterBtn.children('span').html");
    }

    @Test
    void sharedTimelineSurfacesContainNoReactionAjaxOrHtml() throws Exception {
        String projectJs = Files.readString(Path.of("src/main/resources/static/js/project.js"));
        String collectionArticle = Files.readString(Path.of("src/main/resources/templates/collection_article.html"));

        assertThat(projectJs)
                .doesNotContain("/emo/insert", "/emo/delete", "fn_emoUserPop", "emoticon-box", "emoticon-after-btn")
                .doesNotContain("likeMem.html", "simplebarCon.append");
        assertThat(collectionArticle)
                .doesNotContain("/emo/insert", "/emo/delete", "fn_emoUserPop", "emoticon-box", "emoticon-after-btn")
                .doesNotContain("timeLine.emoticonList", "timeLine.emo_user_chk", "likeMem.html", "simplebarCon.append");
    }

    @Test
    void unusedReactionMapperArtifactsAreRemoved() {
        Set<String> timelineMapperFields = Arrays.stream(TimeLineMapperDto.class.getDeclaredFields())
                .map(field -> field.getName())
                .collect(Collectors.toSet());

        assertThat(timelineMapperFields).doesNotContain("emoticonUserMapperDtoList");
        assertThat(Path.of("src/main/java/kr/or/dev/repository/mapper/EmoticonMapperRepository.java")).doesNotExist();
        assertThat(Path.of("src/main/java/kr/or/dev/dto/mapper/EmoticonMapperDto.java")).doesNotExist();
        assertThat(Path.of("src/main/java/kr/or/dev/dto/mapper/EmoticonUserMapperDto.java")).doesNotExist();
        assertThat(Path.of("src/main/java/kr/or/dev/entity/timeline/emoticon_user/EmoticonUser.java")).doesNotExist();
        assertThat(Path.of("src/main/resources/mybatis/mapper/emoticonMapper.xml")).doesNotExist();
    }

    @Test
    void unusedReactionCatalogArtifactsAreRemoved() {
        assertThat(Path.of("src/main/java/kr/or/dev/controller/EmoticonController.java")).doesNotExist();
        assertThat(Path.of("src/main/java/kr/or/dev/service/EmoticonService.java")).doesNotExist();
        assertThat(Path.of("src/main/java/kr/or/dev/repository/EmoticonRepository.java")).doesNotExist();
        assertThat(Path.of("src/main/java/kr/or/dev/entity/timeline/emoticon/Emoticon.java")).doesNotExist();
        for (int index = 1; index <= 5; index++) {
            assertThat(Path.of("src/main/resources/static/image/emoticon_0" + index + ".gif")).doesNotExist();
        }
    }
}
