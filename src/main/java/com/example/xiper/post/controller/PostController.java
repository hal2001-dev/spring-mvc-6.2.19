package com.example.xiper.post.controller;

import com.example.xiper.common.service.ServiceId;
import com.example.xiper.common.web.Flash;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.post.service.PostService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 게시판 화면.
 * <pre>
 * GET    /posts            목록 (page, keyword)
 * GET    /posts/new        글쓰기 폼
 * POST   /posts            등록
 * GET    /posts/{id}       상세
 * GET    /posts/{id}/edit  수정 폼
 * PUT    /posts/{id}       수정   (form + _method=put)
 * DELETE /posts/{id}       삭제   (form + _method=delete)
 * </pre>
 * 등록/수정/삭제 후에는 redirect 해서 새로고침 시 중복 제출을 막는다 (PRG 패턴).
 */
@Controller
@ServiceId("post")
@RequestMapping("/actions/post")
public class PostController {

    private static final String FORM_VIEW = "posts/form";

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "1") int page,
                       @RequestParam(defaultValue = "") String keyword,
                       Model model) {
        model.addAttribute("result", postService.getPage(page, keyword));
        model.addAttribute("keyword", keyword.trim());
        return "posts/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model) {
        model.addAttribute("post", postService.view(id));
        return "posts/detail";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new PostForm());
        return FORM_VIEW;
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") PostForm form, BindingResult bindingResult,
                         RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            return FORM_VIEW;
        }
        long id = postService.create(form);
        Flash.message(redirect, "post.created");
        return "redirect:/actions/post/" + id;
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        model.addAttribute("form", PostForm.from(postService.get(id)));
        model.addAttribute("postId", id);
        return FORM_VIEW;
    }

    @PutMapping("/{id}")
    public String update(@PathVariable long id,
                         @Valid @ModelAttribute("form") PostForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("postId", id);
            return FORM_VIEW;
        }
        postService.update(id, form);
        Flash.message(redirect, "post.updated");
        return "redirect:/actions/post/" + id;
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable long id, RedirectAttributes redirect) {
        postService.delete(id);
        Flash.message(redirect, "post.deleted");
        return "redirect:/actions/post";
    }
}
