package com.example.xiper.sample.controller;

import com.example.xiper.common.code.CodeService;
import com.example.xiper.common.service.ServiceId;
import com.example.xiper.sample.domain.SampleForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** 공통 폼 컴포넌트 견본: GET/POST /actions/sample-form */
@Controller
@ServiceId("sample-form")
@RequestMapping("/actions/sample-form")
public class SampleFormController {

    private static final String VIEW = "samples/form";

    private final CodeService codes;

    public SampleFormController(CodeService codes) {
        this.codes = codes;
    }

    @GetMapping
    public String form(Model model) {
        model.addAttribute("form", new SampleForm());
        return VIEW;
    }

    @PostMapping
    public String submit(@Valid @ModelAttribute("form") SampleForm form, BindingResult bindingResult, Model model) {
        // 선택지 값은 화면에서 조작할 수 있으므로 공통코드에 있는 값인지 서버에서 다시 확인
        rejectUnknownCode(bindingResult, "region", "REGION", form.getRegion());
        rejectUnknownCode(bindingResult, "gender", "GENDER", form.getGender());
        for (String interest : form.getInterests()) {
            rejectUnknownCode(bindingResult, "interests", "INTEREST", interest);
        }
        if (!bindingResult.hasErrors()) {
            model.addAttribute("submitted", true);
            model.addAttribute("interestLabels",
                    form.getInterests().stream().map(v -> codes.label("INTEREST", v)).toList());
        }
        return VIEW;
    }

    private void rejectUnknownCode(BindingResult result, String field, String group, String value) {
        if (value != null && !value.isEmpty() && !result.hasFieldErrors(field) && !codes.contains(group, value)) {
            result.rejectValue(field, "code.invalid", "올바른 값을 선택하세요.");   // 문구는 messages 의 code.invalid
        }
    }
}
