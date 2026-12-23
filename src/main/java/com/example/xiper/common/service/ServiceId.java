package com.example.xiper.common.service;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러가 속한 서비스(= 화면 하나). URL 규칙: <b>{contextRoot}/actions/{서비스ID}/...</b>
 * <pre>
 * &#64;Controller
 * &#64;ServiceId("post")
 * &#64;RequestMapping("/actions/post")           // 반드시 /actions/{이 값} 으로 시작 (기동 시 검사 — ServiceRegistry)
 * public class PostController { … }
 *
 * &#64;RestController
 * &#64;ServiceId("post")
 * &#64;RequestMapping("/actions/post/api/posts")  // 화면이 쓰는 JSON 은 같은 서비스 아래 /api
 * </pre>
 * <ul>
 *   <li>화면 하나 = 서비스 하나. 그 화면의 팝업·API 는 같은 서비스 ID 아래에 둔다 (권한이 화면 단위로 묶이게)</li>
 *   <li>서비스 ID 형식: 영문 소문자로 시작, 소문자·숫자·하이픈 (예: post, post-grid, batch-monitor)</li>
 *   <li>여러 서비스가 함께 쓰는 공통 API(그리드)는 {@link #FROM_PATH}: 주소의 서비스 ID 를 그대로 쓰고,
 *       그 서비스가 실제로 그 자원을 쓰는지는 컨트롤러가 확인한다 (그리드 XML 의 service 속성)</li>
 * </ul>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ServiceId {

    /** 주소의 {serviceId} 경로 변수를 서비스 ID 로 쓰는 공통 컨트롤러. */
    String FROM_PATH = "{serviceId}";

    String value();
}
