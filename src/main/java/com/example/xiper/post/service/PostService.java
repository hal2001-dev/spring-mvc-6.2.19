package com.example.xiper.post.service;

import com.example.xiper.common.file.AttachmentService;
import com.example.xiper.common.paging.PageResult;
import com.example.xiper.post.domain.Post;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.post.exception.ForbiddenWordException;
import com.example.xiper.post.exception.PostNotFoundException;
import com.example.xiper.post.mapper.PostMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PostService {

    public static final int PAGE_SIZE = 10;

    /** 업무 규칙 예시: 제목·내용에 쓸 수 없는 단어. */
    static final List<String> FORBIDDEN_WORDS = List.of("광고", "도박", "스팸");

    private final PostMapper postMapper;
    private final AttachmentService attachments;

    public PostService(PostMapper postMapper, AttachmentService attachments) {
        this.postMapper = postMapper;
        this.attachments = attachments;
    }

    public PageResult<Post> getPage(int page, String keyword) {
        int current = Math.max(page, 1);
        long total = postMapper.count(keyword);
        var posts = postMapper.findPage(keyword, (current - 1) * PAGE_SIZE, PAGE_SIZE);
        return new PageResult<>(posts, current, PAGE_SIZE, total);
    }

    /** 상세 보기: 조회수를 1 올리고 글을 반환한다. */
    @Transactional
    public Post view(long id) {
        if (postMapper.increaseViewCount(id) == 0) {
            throw new PostNotFoundException(id);
        }
        return get(id);
    }

    /** 조회수 변경 없이 글을 반환한다 (수정 폼 등). */
    public Post get(long id) {
        return postMapper.findById(id).orElseThrow(() -> new PostNotFoundException(id));
    }

    @Transactional
    public long create(PostForm form) {
        checkForbiddenWords(form);
        return postMapper.insert(form);
    }

    @Transactional
    public void update(long id, PostForm form) {
        checkForbiddenWords(form);
        if (postMapper.update(id, form) == 0) {
            throw new PostNotFoundException(id);
        }
    }

    @Transactional
    public void delete(long id) {
        if (postMapper.delete(id) == 0) {
            throw new PostNotFoundException(id);
        }
        attachments.deleteAll(PostAttachmentOwner.SERVICE_ID, id);
    }

    private static void checkForbiddenWords(PostForm form) {
        for (String word : FORBIDDEN_WORDS) {
            if (form.getTitle() != null && form.getTitle().contains(word)) {
                throw new ForbiddenWordException("title", word);
            }
            if (form.getContent() != null && form.getContent().contains(word)) {
                throw new ForbiddenWordException("content", word);
            }
        }
    }
}
