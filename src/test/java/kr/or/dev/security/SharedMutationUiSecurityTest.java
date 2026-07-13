package kr.or.dev.security;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class SharedMutationUiSecurityTest {

    @Test
    void sharedMutationFormsUsePostAndExplicitCsrfFields() throws Exception {
        String layer = read("src/main/resources/templates/fragments/common/layerPopCon.html");
        String project = read("src/main/resources/templates/project/project.html");

        assertThat(layer)
                .contains("class=\"fix-form\"", "class=\"timeline-del-form\"", "th:action=\"@{/task/state}\"")
                .doesNotContain("<form action=\"\" method=\"get\" class=\"fix-form\"",
                        "<form action=\"\" method=\"get\" class=\"timeline-del-form\"",
                        "<form action=\"/task/state\" method=\"get\"");
        assertThat(count(layer, "th:name=\"${_csrf.parameterName}\""))
                .as("fixed, delete and task-state forms each carry an explicit CSRF token")
                .isGreaterThanOrEqualTo(7);

        assertThat(project)
                .contains("th:action=\"@{/rep/update}\"", "th:action=\"@{/rep/insert}\"",
                        "th:action=\"@{/task/rate}\"")
                .doesNotContain("<form action=\"/rep/update\"", "<form action=\"/rep/insert\"",
                        "<form action=\"/task/rate\"");
        assertThat(count(project, "th:name=\"${_csrf.parameterName}\""))
                .as("reply and task-rate native forms carry explicit CSRF tokens")
                .isGreaterThanOrEqualTo(3);
    }

    @Test
    void sharedAjaxMutationCallersUsePostAndGlobalCsrfHook() throws Exception {
        String head = read("src/main/resources/templates/fragments/common/head.html");
        String projectJs = read("src/main/resources/static/js/project.js");
        String mainJs = read("src/main/resources/static/js/main.js");
        String projectList = read("src/main/resources/templates/projectList.html");
        String projectMain = read("src/main/resources/templates/project/main.html");
        String collection = read("src/main/resources/templates/collection_article.html");

        assertThat(head).contains("$.ajaxSetup", "_csrf_header", "setRequestHeader");
        assertPostCaller(projectJs, "/coll/insert");
        assertPostCaller(projectJs, "/coll/delete");
        assertPostCaller(projectJs, "/imp/insert");
        assertPostCaller(projectJs, "/imp/delete");
        assertPostCaller(mainJs, "/imp/insert");
        assertPostCaller(mainJs, "/imp/delete");
        assertPostCaller(projectList, "/imp/insert");
        assertPostCaller(projectList, "/imp/delete");
        assertPostCaller(projectMain, "/imp/insert");
        assertPostCaller(projectMain, "/imp/delete");
        assertPostCaller(collection, "/coll/insert");
        assertPostCaller(collection, "/coll/delete");
    }

    @Test
    void todoCompletionCallerDoesNotSendClientCalculatedRate() throws Exception {
        String projectJs = read("src/main/resources/static/js/project.js");
        assertThat(projectJs).doesNotContain("todo_rate:", "name=todo_rate");
    }

    private void assertPostCaller(String source, String endpoint) {
        int endpointIndex = source.indexOf("url : \"" + endpoint + "\"");
        assertThat(endpointIndex).as("caller exists for %s", endpoint).isGreaterThanOrEqualTo(0);
        String ajaxBlock = source.substring(endpointIndex, Math.min(source.length(), endpointIndex + 180));
        assertThat(ajaxBlock).as("%s uses POST", endpoint).contains("method : \"post\"");
    }

    private int count(String source, String needle) {
        return (source.length() - source.replace(needle, "").length()) / needle.length();
    }

    private String read(String path) throws Exception {
        return Files.readString(Path.of(path));
    }
}
