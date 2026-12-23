package com.example.xiper.post.service;

import com.example.xiper.common.grid.GridDataProvider;
import com.example.xiper.common.grid.GridQuery;
import com.example.xiper.common.grid.GridValidationException;
import com.example.xiper.common.paging.PageResult;
import com.example.xiper.post.domain.Post;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.post.mapper.PostMapper;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Validator;

/**
 * grids/posts.xml 의 데이터 제공자 (provider="postGridProvider").
 * 검색 조건: keyword (제목·내용).
 */
@Component("postGridProvider")
@Transactional(readOnly = true)
public class PostGridProvider implements GridDataProvider {

    private final PostMapper repository;
    private final PostService postService;
    private final Validator validator;

    public PostGridProvider(PostMapper repository, PostService postService, Validator validator) {
        this.repository = repository;
        this.postService = postService;
        this.validator = validator;
    }

    @Override
    public PageResult<Post> fetch(GridQuery query) {
        String keyword = query.param("keyword");
        long total = repository.count(keyword);
        List<Post> rows = repository.findGridPage(keyword, query.sorts(), query.offset(), query.size());
        return new PageResult<>(rows, query.page(), query.size(), total);
    }

    /**
     * 셀 수정 — 화면 수정과 같은 규칙: PostForm 검증(@NotBlank·@Size) + PostService 금지어 검사.
     */
    @Override
    @Transactional
    public Object update(String key, Map<String, Object> changes) {
        long id = parseId(key);
        PostForm form = PostForm.from(postService.get(id));       // 없으면 POST_NOT_FOUND
        changes.forEach((field, value) -> {
            String text = value == null ? null : value.toString();
            switch (field) {
                case "title" -> form.setTitle(text);
                case "author" -> form.setAuthor(text);
                default -> throw new IllegalArgumentException("처리하지 않는 필드: " + field);
            }
        });

        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "postForm");
        validator.validate(form, errors);
        if (errors.hasErrors()) {
            throw new GridValidationException(errors);
        }
        postService.update(id, form);
        return postService.get(id);
    }

    private static long parseId(String key) {
        try {
            return Long.parseLong(key);
        } catch (NumberFormatException e) {
            throw new com.example.xiper.post.exception.PostNotFoundException(-1);
        }
    }

}
