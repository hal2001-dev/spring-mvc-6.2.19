package com.example.xiper.post.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 글쓰기/수정 폼 바인딩 객체. */
public class PostForm {

    @NotBlank(message = "{valid.post.title.required}")
    @Size(max = 200, message = "{valid.post.title.size}")
    private String title;

    @NotBlank(message = "{valid.post.author.required}")
    @Size(max = 50, message = "{valid.post.author.size}")
    private String author;

    @NotBlank(message = "{valid.post.content.required}")
    private String content;

    public static PostForm from(Post post) {
        PostForm form = new PostForm();
        form.setTitle(post.title());
        form.setAuthor(post.author());
        form.setContent(post.content());
        return form;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
