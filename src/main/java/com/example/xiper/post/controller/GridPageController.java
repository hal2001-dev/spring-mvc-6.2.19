package com.example.xiper.post.controller;

import com.example.xiper.common.service.ServiceId;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 그리드 견본 화면. 화면은 틀만 그리고, 컬럼·데이터는 /actions/post-grid/api/grids/posts/* 에서 받는다. */
@Controller
@ServiceId("post-grid")
public class GridPageController {

    @GetMapping("/actions/post-grid")
    public String posts() {
        return "grids/posts";
    }
}
