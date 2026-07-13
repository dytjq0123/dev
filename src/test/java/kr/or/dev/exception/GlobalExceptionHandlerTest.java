package kr.or.dev.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.NoSuchElementException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @Test
    void missingEntityReturnsSafeNotFoundProblem() throws Exception {
        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new MissingEntityController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(get("/missing").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("리소스를 찾을 수 없습니다."))
                .andExpect(jsonPath("$.detail").value("요청한 데이터가 존재하지 않습니다."));
    }

    @RestController
    private static class MissingEntityController {
        @GetMapping("/missing")
        void missing() {
            throw new NoSuchElementException("sensitive database detail");
        }
    }
}
