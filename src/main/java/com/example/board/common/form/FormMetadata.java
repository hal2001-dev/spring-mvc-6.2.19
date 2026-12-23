package com.example.board.common.form;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.metadata.ConstraintDescriptor;
import jakarta.validation.metadata.PropertyDescriptor;
import java.lang.annotation.Annotation;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/**
 * 폼 객체의 Bean Validation 제약을 읽어 화면 속성으로 돌려준다.
 * 공통 폼 컴포넌트(fragments/form.html)가 필수 표시(*)·required·maxlength·min·max 를 자동으로 붙이는 데 쓴다.
 * → 검증 규칙은 폼 클래스 한곳에만 쓰고, 화면은 그 규칙을 따라간다.
 *
 * <p>템플릿: {@code ${@formMeta.required(target, 'title')}}. 단순 필드명만 지원한다 (a.b 같은 중첩 경로 X).
 */
@Component("formMeta")
public class FormMetadata implements DisposableBean {

    private final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    private final Validator validator = factory.getValidator();
    private final Map<String, Set<ConstraintDescriptor<?>>> cache = new ConcurrentHashMap<>();

    /** @NotNull·@NotBlank·@NotEmpty·@AssertTrue 가 있으면 필수. */
    public boolean required(Object form, String field) {
        return has(form, field, NotNull.class) || has(form, field, NotBlank.class)
                || has(form, field, NotEmpty.class) || has(form, field, AssertTrue.class);
    }

    /** @Size(max) → maxlength. 제한이 없으면 null (속성 안 붙음). */
    public Integer maxLength(Object form, String field) {
        return constraints(form, field).stream()
                .filter(c -> c.getAnnotation() instanceof Size)
                .map(c -> ((Size) c.getAnnotation()).max())
                .filter(max -> max < Integer.MAX_VALUE)
                .min(Integer::compare).orElse(null);
    }

    /** @Min → number input 의 min. */
    public Long min(Object form, String field) {
        return constraints(form, field).stream()
                .filter(c -> c.getAnnotation() instanceof Min)
                .map(c -> ((Min) c.getAnnotation()).value())
                .max(Long::compare).orElse(null);
    }

    /** @Max → number input 의 max. */
    public Long max(Object form, String field) {
        return constraints(form, field).stream()
                .filter(c -> c.getAnnotation() instanceof Max)
                .map(c -> ((Max) c.getAnnotation()).value())
                .min(Long::compare).orElse(null);
    }

    private boolean has(Object form, String field, Class<? extends Annotation> type) {
        return constraints(form, field).stream().anyMatch(c -> type.isInstance(c.getAnnotation()));
    }

    /** 그리드처럼 폼 객체 없이 클래스만 아는 경우. */
    public boolean required(Class<?> formClass, String field) {
        return constraints(formClass, field).stream().anyMatch(c -> c.getAnnotation() instanceof NotNull
                || c.getAnnotation() instanceof NotBlank || c.getAnnotation() instanceof NotEmpty
                || c.getAnnotation() instanceof AssertTrue);
    }

    public Integer maxLength(Class<?> formClass, String field) {
        return constraints(formClass, field).stream()
                .filter(c -> c.getAnnotation() instanceof Size)
                .map(c -> ((Size) c.getAnnotation()).max())
                .filter(max -> max < Integer.MAX_VALUE)
                .min(Integer::compare).orElse(null);
    }

    private Set<ConstraintDescriptor<?>> constraints(Object form, String field) {
        return form == null ? Set.of() : constraints(form.getClass(), field);
    }

    private Set<ConstraintDescriptor<?>> constraints(Class<?> type, String field) {
        if (type == null || field == null) {
            return Set.of();
        }
        return cache.computeIfAbsent(type.getName() + "#" + field, key -> {
            PropertyDescriptor property = validator.getConstraintsForClass(type).getConstraintsForProperty(field);
            return property == null ? Set.of() : property.getConstraintDescriptors();
        });
    }

    @Override
    public void destroy() {
        factory.close();
    }
}
