package com.example.xiper.common.file;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.service.ServiceId;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.multipart.MultipartFile;

/**
 * 공통 첨부 파일 API. 업무는 컨트롤러 대신 {@link AttachmentOwner} 만 구현한다.
 * <pre>
 * GET    /actions/{serviceId}/api/files/{refId}          목록
 * POST   /actions/{serviceId}/api/files/{refId}          업로드 (multipart, 이름 file, 한 번에 하나)
 * PUT    /actions/{serviceId}/api/files/{refId}/order    순서 변경 {"ids":[3,1,2]}
 * GET    /actions/{serviceId}/api/files/{refId}/{id}     다운로드
 * DELETE /actions/{serviceId}/api/files/{refId}/{id}     삭제
 * </pre>
 * 바꾸는 요청은 모두 바뀐 뒤의 목록을 돌려준다.
 */
@RestController
@ServiceId(ServiceId.FROM_PATH)
@RequestMapping("/actions/{serviceId}/api/files/{refId}")
public class AttachmentApiController {

    private final AttachmentService service;

    public AttachmentApiController(AttachmentService service) {
        this.service = service;
    }

    @GetMapping
    public AttachmentList list(@PathVariable String serviceId, @PathVariable long refId,
                               @SessionAttribute(name = RequestContext.LOGIN_USER, required = false) String userId) {
        return service.list(serviceId, refId, userId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AttachmentList upload(@PathVariable String serviceId, @PathVariable long refId,
                                 @RequestParam("file") MultipartFile file,
                                 @SessionAttribute(name = RequestContext.LOGIN_USER, required = false) String userId) {
        return service.upload(serviceId, refId, file, userId);
    }

    public record OrderRequest(List<Long> ids) {
    }

    @PutMapping("/order")
    public AttachmentList reorder(@PathVariable String serviceId, @PathVariable long refId,
                                  @RequestBody OrderRequest request,
                                  @SessionAttribute(name = RequestContext.LOGIN_USER, required = false) String userId) {
        return service.reorder(serviceId, refId, request.ids(), userId);
    }

    @DeleteMapping("/{id}")
    public AttachmentList delete(@PathVariable String serviceId, @PathVariable long refId, @PathVariable long id,
                                 @SessionAttribute(name = RequestContext.LOGIN_USER, required = false) String userId) {
        return service.delete(serviceId, refId, id, userId);
    }

    /** 항상 내려받기(attachment)·octet-stream — 올린 HTML·SVG 가 우리 주소에서 열려 스크립트가 실행되지 않게. */
    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(@PathVariable String serviceId, @PathVariable long refId, @PathVariable long id,
                                             @SessionAttribute(name = RequestContext.LOGIN_USER, required = false) String userId) {
        AttachmentService.Download file = service.download(serviceId, refId, id, userId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(file.path()));
    }
}
