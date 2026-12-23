package com.example.xiper.post.controller;

import com.example.xiper.common.paging.PageResult;
import com.example.xiper.common.service.ServiceId;
import com.example.xiper.post.domain.Post;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.post.service.PostService;
import jakarta.validation.Valid;
import java.net.URI;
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

/**
 * 게시판 JSON API. 오류는 GlobalExceptionResolver 가 JSON(ErrorResponse)으로 응답한다.
 */
@RestController
@ServiceId("post")
@RequestMapping("/actions/post/api/posts")
public class PostApiController {

    private final PostService postService;

    public PostApiController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping
    public PageResult<Post> list(@RequestParam(defaultValue = "1") int page,
                                 @RequestParam(defaultValue = "") String keyword) {
        return postService.getPage(page, keyword);
    }

    @GetMapping("/{id}")
    public Post get(@PathVariable long id) {
        return postService.get(id);
    }

    @PostMapping
    public ResponseEntity<Post> create(@Valid @RequestBody PostForm form) {
        long id = postService.create(form);
        return ResponseEntity.created(URI.create("/actions/post/api/posts/" + id)).body(postService.get(id));
    }

    @PutMapping("/{id}")
    public Post update(@PathVariable long id, @Valid @RequestBody PostForm form) {
        postService.update(id, form);
        return postService.get(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        postService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
