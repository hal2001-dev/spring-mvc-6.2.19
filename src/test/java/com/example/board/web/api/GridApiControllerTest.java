package com.example.board.web.api;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.board.grid.GridService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class GridApiControllerTest {

    private final GridService service = mock(GridService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new GridApiController(service, new com.example.board.grid.GridRegistry(false)))
            .setHandlerExceptionResolvers(new com.example.board.web.error.GlobalExceptionResolver(
                    new com.fasterxml.jackson.databind.ObjectMapper(), true))
            .build();

    @Test
    void 그리드는_XML_의_service_주소로만_열린다() throws Exception {
        // posts.xml 은 service="post-grid" — 다른 서비스 주소로는 "없는 그리드" 404
        mvc.perform(get("/actions/post/api/grids/posts/meta"))
                .andExpect(status().isNotFound())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("GRID_NOT_FOUND"));
        mvc.perform(get("/actions/post-grid/api/grids/posts/meta")).andExpect(status().isOk());
    }

    @Test
    void 정렬_하나도_쉼표로_쪼개지지_않는다() throws Exception {
        mvc.perform(get("/actions/post-grid/api/grids/posts/data").param("sort", "title,asc").param("keyword", "봄"))
                .andExpect(status().isOk());
        verify(service).data(eq("posts"), anyInt(), anyInt(), eq(List.of("title,asc")), eq(Map.of("keyword", "봄")));
    }

    @Test
    void 여러_정렬은_순서대로() throws Exception {
        mvc.perform(get("/actions/post-grid/api/grids/posts/data").param("sort", "author,desc", "id,asc").param("page", "2"))
                .andExpect(status().isOk());
        verify(service).data(eq("posts"), eq(2), eq(0), eq(List.of("author,desc", "id,asc")), eq(Map.of()));
    }
}
