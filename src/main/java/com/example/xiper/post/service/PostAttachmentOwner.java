package com.example.xiper.post.service;

import com.example.xiper.common.file.AttachmentOwner;
import com.example.xiper.post.exception.PostNotFoundException;
import com.example.xiper.post.mapper.PostMapper;
import org.springframework.stereotype.Component;

/** 게시글 첨부. 데모는 로그인한 누구나 글을 고칠 수 있으므로 글이 있는지만 본다 (작성자 권한이 생기면 checkWritable 에). */
@Component
public class PostAttachmentOwner implements AttachmentOwner {

    static final String SERVICE_ID = "post";

    private final PostMapper postMapper;

    public PostAttachmentOwner(PostMapper postMapper) {
        this.postMapper = postMapper;
    }

    @Override
    public String serviceId() {
        return SERVICE_ID;
    }

    @Override
    public void checkReadable(long refId) {
        if (postMapper.findById(refId).isEmpty()) {
            throw new PostNotFoundException(refId);
        }
    }

    @Override
    public void checkWritable(long refId) {
        checkReadable(refId);
    }
}
