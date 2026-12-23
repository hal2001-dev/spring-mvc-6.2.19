package com.example.xiper.common.file;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.example.xiper.common.RequestContext;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AttachmentApiControllerTest {

    final AttachmentService service = mock(AttachmentService.class);
    final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AttachmentApiController(service)).build();

    @Test
    void 권한_확인에_쓸_로그인_사용자를_넘긴다() throws Exception {
        String url = "/actions/post/api/files/1";
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", new byte[]{1});
        mvc.perform(get(url).sessionAttr(RequestContext.LOGIN_USER, "hong"));
        mvc.perform(multipart(url).file(file).sessionAttr(RequestContext.LOGIN_USER, "hong"));
        mvc.perform(put(url + "/order").contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[2,1]}")
                .sessionAttr(RequestContext.LOGIN_USER, "hong"));
        mvc.perform(delete(url + "/5").sessionAttr(RequestContext.LOGIN_USER, "hong"));

        verify(service).list("post", 1, "hong");
        verify(service).upload("post", 1, file, "hong");
        verify(service).reorder("post", 1, List.of(2L, 1L), "hong");
        verify(service).delete("post", 1, 5, "hong");
    }
}
