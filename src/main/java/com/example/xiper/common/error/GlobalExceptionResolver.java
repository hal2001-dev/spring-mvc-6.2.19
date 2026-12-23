package com.example.xiper.common.error;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 전역 예외 처리기. 컨트롤러에서 처리되지 않은 예외를 받아
 * <ol>
 *   <li>예외 → {@link ErrorCode}·사용자 메시지·상세 정보로 변환하고</li>
 *   <li>traceId 와 함께 로그를 남긴 뒤 (4xx WARN 한 줄, 5xx ERROR + 스택)</li>
 *   <li>요청 종류에 맞게 출력한다.
 *     <ul>
 *       <li>JSON: @ResponseBody/@RestController, /actions/{서비스ID}/api/**·/api/**, AJAX(X-Requested-With), Accept: application/json</li>
 *       <li>HTML: 그 외(브라우저 화면·form 전송) → error/error 화면</li>
 *     </ul>
 *   </li>
 * </ol>
 * WebConfig 에서 ExceptionHandlerExceptionResolver 바로 다음에 등록하므로,
 * 컨트롤러 안의 @ExceptionHandler 가 있으면 그쪽이 먼저 처리한다.
 */
public class GlobalExceptionResolver implements HandlerExceptionResolver {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionResolver.class);

    public static final String ERROR_VIEW = "error/error";

    private final ObjectMapper objectMapper;
    private final boolean includeDetail;
    /** 다국어 메시지. null 이면 ErrorCode·예외의 한국어 기본 문장 (단위 테스트용 생성자). */
    private final org.springframework.context.MessageSource messageSource;

    /**
     * @param includeDetail true 면 응답에 상세 정보(detail)를 포함한다. 운영에서는 false.
     */
    public GlobalExceptionResolver(ObjectMapper objectMapper, boolean includeDetail) {
        this(objectMapper, includeDetail, null);
    }

    public GlobalExceptionResolver(ObjectMapper objectMapper, boolean includeDetail,
                                   org.springframework.context.MessageSource messageSource) {
        this.objectMapper = objectMapper;
        this.includeDetail = includeDetail;
        this.messageSource = messageSource;
    }

    @Override
    public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response,
                                         Object handler, Exception ex) {
        java.util.Locale locale = org.springframework.web.servlet.support.RequestContextUtils.getLocale(request);
        Resolved error = localize(resolve(ex, response, locale), ex, locale);
        // AccessLogFilter 가 만든 추적 ID 를 같이 써서 접속 로그·애플리케이션 로그와 연결
        Object existing = request.getAttribute(RequestContext.TRACE_ID);
        String traceId = existing != null ? existing.toString() : RequestContext.newTraceId();
        request.setAttribute(RequestContext.ERROR_CODE, error.code.name());
        log(request, error, traceId, ex);

        if (response.isCommitted()) {
            return new ModelAndView(); // 이미 응답이 나가는 중이면 덧쓸 수 없음
        }

        ErrorResponse body = new ErrorResponse(
                error.code.status().value(),
                error.code.name(),
                error.userMessage,
                request.getRequestURI(),
                traceId,
                OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(),
                includeDetail ? error.detail : null,
                error.fieldErrors);

        response.setStatus(body.status());
        if (wantsJson(request, handler)) {
            return writeJson(response, body);
        }
        ModelAndView mav = new ModelAndView(ERROR_VIEW);
        mav.addObject("error", body);
        mav.addObject("formSubmit", !"GET".equalsIgnoreCase(request.getMethod()));
        mav.setStatus(HttpStatus.valueOf(body.status()));
        return mav;
    }

    // ---------------------------------------------------------------- 예외 → 오류 정보

    private record Resolved(ErrorCode code, String userMessage, String detail,
                            List<ErrorResponse.FieldError> fieldErrors) {
        Resolved(ErrorCode code, String detail) {
            this(code, code.message(), detail, List.of());
        }
    }

    /** 사용자 메시지를 요청 언어로. 키: BusinessException 의 키 → "error.{코드}" → 기본 한국어 순. */
    private Resolved localize(Resolved error, Exception ex, java.util.Locale locale) {
        if (messageSource == null) {
            return error;
        }
        String message = error.userMessage;
        if (ex instanceof BusinessException be && be.getMessageKey() != null) {
            message = messageSource.getMessage(be.getMessageKey(), be.getMessageArgs(),
                    messageSource.getMessage("error." + error.code.name(), null, be.getUserMessage(), locale), locale);
        } else if (error.userMessage.equals(error.code.message())) {
            message = messageSource.getMessage("error." + error.code.name(), null, error.userMessage, locale);
        }
        return new Resolved(error.code, message, error.detail, error.fieldErrors);
    }

    /** 필드 오류 문장: 검증기가 이미 요청 언어로 만든 문장, 형식 변환 오류(typeMismatch)는 messages 에서. */
    private String fieldMessage(org.springframework.validation.FieldError f, java.util.Locale locale) {
        if (messageSource == null) {
            return f.getDefaultMessage();
        }
        try {
            return messageSource.getMessage(f, locale);
        } catch (org.springframework.context.NoSuchMessageException e) {
            return f.getDefaultMessage();
        }
    }

    private Resolved resolve(Exception ex, HttpServletResponse response, java.util.Locale locale) {
        if (ex instanceof BusinessException be) {
            return new Resolved(be.getErrorCode(), be.getUserMessage(), be.getDetail(), List.of());
        }
        // @Valid @RequestBody 실패(MethodArgumentNotValidException), @ModelAttribute 바인딩 실패
        if (ex instanceof com.example.xiper.common.grid.GridValidationException gv) {
            ex = gv.toBindException();
        }
        if (ex instanceof BindException be) {
            List<ErrorResponse.FieldError> fields = be.getFieldErrors().stream()
                    .map(f -> new ErrorResponse.FieldError(f.getField(), f.getRejectedValue(), fieldMessage(f, locale)))
                    .toList();
            return new Resolved(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.message(),
                    fields.size() + "개 필드 검증 실패", fields);
        }
        if (ex instanceof HandlerMethodValidationException hmv) {
            List<ErrorResponse.FieldError> fields = hmv.getParameterValidationResults().stream()
                    .flatMap(r -> r.getResolvableErrors().stream().map(e -> new ErrorResponse.FieldError(
                            r.getMethodParameter().getParameterName(), r.getArgument(), e.getDefaultMessage())))
                    .toList();
            return new Resolved(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.message(),
                    "파라미터 검증 실패", fields);
        }
        if (ex instanceof MethodArgumentTypeMismatchException tm) {
            return new Resolved(ErrorCode.BAD_REQUEST,
                    "파라미터 '" + tm.getName() + "' 값 '" + tm.getValue() + "' 의 형식이 올바르지 않습니다.");
        }
        if (ex instanceof MissingServletRequestParameterException mp) {
            return new Resolved(ErrorCode.BAD_REQUEST, "필수 파라미터 '" + mp.getParameterName() + "' 누락");
        }
        if (ex instanceof HttpMessageNotReadableException) {
            return new Resolved(ErrorCode.BAD_REQUEST, "요청 본문을 읽을 수 없음: "
                    + NestedExceptionUtils.getMostSpecificCause(ex).getMessage());
        }
        if (ex instanceof HttpRequestMethodNotSupportedException nm) {
            if (nm.getSupportedHttpMethods() != null) {
                response.setHeader("Allow", String.join(", ",
                        nm.getSupportedHttpMethods().stream().map(Object::toString).toList()));
            }
            return new Resolved(ErrorCode.METHOD_NOT_ALLOWED, nm.getMessage());
        }
        if (ex instanceof HttpMediaTypeNotSupportedException) {
            return new Resolved(ErrorCode.UNSUPPORTED_MEDIA_TYPE, ex.getMessage());
        }
        if (ex instanceof NoHandlerFoundException || ex instanceof NoResourceFoundException) {
            return new Resolved(ErrorCode.NOT_FOUND, ex.getMessage());
        }
        // 컨테이너 한도(AttachmentService.REQUEST_LIMIT_MB) 초과. 설정 한도 초과는 AttachmentService 가 먼저 잡는다
        if (ex instanceof MaxUploadSizeExceededException) {
            return new Resolved(ErrorCode.FILE_TOO_LARGE, ex.getMessage());
        }
        if (ex instanceof MultipartException) {
            return new Resolved(ErrorCode.BAD_REQUEST, "업로드 본문을 읽을 수 없음: "
                    + NestedExceptionUtils.getMostSpecificCause(ex).getMessage());
        }
        if (ex instanceof MissingServletRequestPartException mp) {
            return new Resolved(ErrorCode.BAD_REQUEST, "업로드 항목 '" + mp.getRequestPartName() + "' 누락");
        }
        // 그 밖의 Spring MVC 표준 예외 (상태 코드를 알고 있음)
        if (ex instanceof org.springframework.web.ErrorResponse er) {
            return new Resolved(ErrorCode.fromStatus(er.getStatusCode().value()), ex.getMessage());
        }
        // 예상하지 못한 예외: 사용자에게는 일반 메시지, 상세는 원인까지
        Throwable root = NestedExceptionUtils.getMostSpecificCause(ex);
        String detail = ex.getClass().getSimpleName() + ": " + ex.getMessage()
                + (root != ex ? " (원인: " + root.getClass().getSimpleName() + ": " + root.getMessage() + ")" : "");
        return new Resolved(ErrorCode.INTERNAL_ERROR, detail);
    }

    // ---------------------------------------------------------------- 로그

    private void log(HttpServletRequest request, Resolved error, String traceId, Exception ex) {
        String line = "[{}] {} {} {} → {} {} | {}";
        Object[] args = {traceId, request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName(),
                error.code.status().value(), error.code.name(), error.detail};
        if (error.code.status().is5xxServerError()) {
            log.error(line, appendThrowable(args, ex));
        } else {
            log.warn(line, args);
        }
    }

    private static Object[] appendThrowable(Object[] args, Throwable t) {
        Object[] withThrowable = java.util.Arrays.copyOf(args, args.length + 1);
        withThrowable[args.length] = t; // SLF4J: 마지막 인자가 Throwable 이면 스택 출력
        return withThrowable;
    }

    // ---------------------------------------------------------------- 출력 형식

    /** JSON 으로 응답해야 하는 요청인지. ControlInterceptor 도 같은 기준을 쓴다. */
    public static boolean wantsJson(HttpServletRequest request, Object handler) {
        if (handler instanceof HandlerMethod hm
                && (hm.hasMethodAnnotation(ResponseBody.class)
                || AnnotatedElementUtils.hasAnnotation(hm.getBeanType(), ResponseBody.class))) {
            return true;
        }
        if (com.example.xiper.common.service.ServicePaths.isApi(
                request.getRequestURI().substring(request.getContextPath().length()))) {
            return true;
        }
        if ("XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
            return true;
        }
        String accept = request.getHeader("Accept");
        return accept != null && accept.contains("json") && !accept.contains("text/html");
    }

    private ModelAndView writeJson(HttpServletResponse response, ErrorResponse body) {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        try {
            objectMapper.writeValue(response.getOutputStream(), body);
        } catch (IOException e) {
            log.warn("[{}] 오류 응답 쓰기 실패: {}", body.traceId(), e.toString());
        }
        return new ModelAndView(); // 빈 ModelAndView = 처리 완료, 뷰 렌더링 없음
    }
}
