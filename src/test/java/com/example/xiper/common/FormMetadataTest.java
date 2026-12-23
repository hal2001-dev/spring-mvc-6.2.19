package com.example.xiper.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.xiper.common.code.CodeService;
import com.example.xiper.common.form.FormMetadata;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.sample.domain.SampleForm;
import org.junit.jupiter.api.Test;

class FormMetadataTest {

    FormMetadata meta = new FormMetadata();
    SampleForm sample = new SampleForm();

    @Test
    void 필수_여부는_검증_어노테이션으로_판단() {
        assertThat(meta.required(sample, "name")).isTrue();       // @NotBlank
        assertThat(meta.required(sample, "age")).isTrue();        // @NotNull
        assertThat(meta.required(sample, "interests")).isTrue();  // @NotEmpty
        assertThat(meta.required(sample, "agree")).isTrue();      // @AssertTrue
        assertThat(meta.required(sample, "birthDate")).isFalse(); // @Past 만
        assertThat(meta.required(sample, "newsletter")).isFalse();
        assertThat(meta.required(sample, "없는필드")).isFalse();
    }

    @Test
    void Size_max_는_maxlength_Min_Max_는_범위() {
        assertThat(meta.maxLength(new PostForm(), "title")).isEqualTo(200);
        assertThat(meta.maxLength(new PostForm(), "content")).isNull();
        assertThat(meta.min(sample, "age")).isEqualTo(1L);
        assertThat(meta.max(sample, "age")).isEqualTo(150L);
        assertThat(meta.min(sample, "name")).isNull();
    }

    @Test
    void 공통코드() {
        CodeService codes = new CodeService();
        assertThat(codes.get("REGION")).extracting("value").contains("SEOUL", "BUSAN");
        assertThat(codes.contains("GENDER", "M")).isTrue();
        assertThat(codes.contains("GENDER", "X")).isFalse();
        assertThat(codes.label("REGION", "SEOUL")).isEqualTo("서울");
        assertThatThrownBy(() -> codes.get("없는그룹")).isInstanceOf(IllegalArgumentException.class);
    }
}
