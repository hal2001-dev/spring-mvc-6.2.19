package com.example.xiper.sample.controller;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.code.CodeService;
import com.example.xiper.common.service.ServiceId;
import com.example.xiper.common.task.TaskProgress;
import com.example.xiper.common.task.TaskProgressRegistry;
import com.example.xiper.common.tree.TreeNode;
import com.example.xiper.post.service.PostService;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * UI 컴포넌트 견본 (/actions/sample-ui). 트리·레이어 팝업·toast·메시지·ajax 로딩·진행률.
 */
@Controller
@ServiceId("sample-ui")
@RequestMapping("/actions/sample-ui")
public class SampleUiController {

    private static final Map<String, String> GROUP_LABELS =
            Map.of("REGION", "지역", "GENDER", "성별", "INTEREST", "관심 분야");

    /** 평면 목록 → 트리 예시 (실제로는 메뉴 테이블 SELECT 결과). id, parentId, 이름. */
    private static final List<String[]> MENU_ROWS = List.of(
            new String[]{"M1", null, "게시판"},
            new String[]{"M11", "M1", "목록"},
            new String[]{"M12", "M1", "글쓰기"},
            new String[]{"M2", null, "모니터링"},
            new String[]{"M21", "M2", "배치"},
            new String[]{"M22", "M2", "접속"},
            new String[]{"M221", "M22", "세션별"},
            new String[]{"M222", "M22", "느린 URL"},
            new String[]{"M3", null, "견본"},
            new String[]{"M31", "M3", "폼"},
            new String[]{"M32", "M3", "UI"});

    private final CodeService codes;
    private final PostService postService;
    private final TaskProgressRegistry tasks;
    private final TaskScheduler scheduler;

    public SampleUiController(CodeService codes, PostService postService, TaskProgressRegistry tasks,
                              TaskScheduler scheduler) {
        this.codes = codes;
        this.postService = postService;
        this.tasks = tasks;
        this.scheduler = scheduler;
    }

    @GetMapping
    public String page() {
        return "samples/ui";
    }

    /** 레이어 팝업 내용 — 조각만 돌려준다 (XiperUI.popup({url}) 이 innerHTML 로 넣음). */
    @GetMapping("/popup/posts")
    public String postPicker(@RequestParam(defaultValue = "") String keyword,
                             @RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("result", postService.getPage(Math.max(1, page), keyword));
        model.addAttribute("keyword", keyword);
        return "samples/popup-posts :: content";
    }

    /**
     * 트리 데이터. parentId 없으면 최상위, 있으면 그 하위 (지연 로딩).
     *  - "메뉴": 평면 목록을 TreeNode.build 로 한 번에
     *  - "공통코드": 그룹만 먼저, 코드는 펼칠 때 서버에서
     */
    @GetMapping("/api/tree")
    @ResponseBody
    public List<TreeNode> tree(@RequestParam(required = false) String parentId) {
        if (parentId == null) {
            List<TreeNode> groups = codes.groupNames().stream()
                    .map(g -> TreeNode.lazy("CODE:" + g, GROUP_LABELS.getOrDefault(g, g)))
                    .toList();
            return List.of(
                    TreeNode.branch("MENU", "메뉴", TreeNode.build(MENU_ROWS, r -> r[0], r -> r[1], r -> r[2])),
                    TreeNode.branch("CODE", "공통코드", groups));
        }
        if (parentId.startsWith("CODE:")) {
            String group = parentId.substring("CODE:".length());
            if (!codes.groupNames().contains(group)) {
                return List.of();
            }
            return codes.get(group).stream()
                    .map(c -> TreeNode.leaf(parentId + ":" + c.value(), c.label(), Map.of("code", c.value())))
                    .toList();
        }
        return List.of();
    }

    /** 데모 작업 시작 — 5단계를 0.6초 간격으로 진행. fail=true 면 4단계에서 실패. */
    @PostMapping("/api/tasks")
    @ResponseBody
    public Map<String, String> startTask(@RequestParam(defaultValue = "false") boolean fail, HttpSession session) {
        String owner = String.valueOf(session.getAttribute(RequestContext.LOGIN_USER));
        String id = tasks.start(owner, "시작");
        runStep(id, 1, fail);
        return Map.of("id", id);
    }

    @GetMapping("/api/tasks/{id}")
    @ResponseBody
    public TaskProgress task(@PathVariable String id, HttpSession session) {
        return tasks.get(id, String.valueOf(session.getAttribute(RequestContext.LOGIN_USER)));
    }

    /** 로딩 표시 확인용 — 지정 시간 뒤 응답 (최대 3초). */
    @GetMapping("/api/slow")
    @ResponseBody
    public Map<String, Object> slow(@RequestParam(defaultValue = "1500") long ms) throws InterruptedException {
        long wait = Math.max(0, Math.min(ms, 3000));
        Thread.sleep(wait);
        return Map.of("waitedMs", wait);
    }

    private void runStep(String id, int step, boolean fail) {
        // 스레드를 붙잡고 sleep 하지 않고, 다음 단계를 예약한다 (스케줄러 스레드 4개를 오래 점유하지 않게).
        scheduler.schedule(() -> {
            if (fail && step == 4) {
                tasks.fail(id, "4단계에서 실패 (데모)");
                return;
            }
            if (step == 5) {
                tasks.done(id, "5건 처리 완료");
                return;
            }
            tasks.update(id, step * 20, step + "/5 처리 중");
            runStep(id, step + 1, fail);
        }, Instant.now().plus(Duration.ofMillis(600)));
    }
}
