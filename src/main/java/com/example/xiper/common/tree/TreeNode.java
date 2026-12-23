package com.example.xiper.common.tree;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * BoardUI.tree 가 그리는 노드. JSON 으로 그대로 내려 준다.
 *
 * @param children null 이면 "아직 안 불러옴" → 펼칠 때 ?parentId={id} 로 요청 (지연 로딩).
 *                 빈 목록이면 하위 없음.
 * @param leaf     true 면 펼치기 표시 없음
 * @param data     화면에서 쓸 추가 값 (선택 시 node.data 로 받음)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TreeNode(String id, String label, Boolean leaf, Boolean checked, List<TreeNode> children, Object data) {

    /** 끝 노드. */
    public static TreeNode leaf(String id, String label, Object data) {
        return new TreeNode(id, label, true, null, null, data);
    }

    /** 하위를 나중에 불러올 노드. */
    public static TreeNode lazy(String id, String label) {
        return new TreeNode(id, label, false, null, null, null);
    }

    /** 하위를 같이 내려 주는 노드. */
    public static TreeNode branch(String id, String label, List<TreeNode> children) {
        return new TreeNode(id, label, false, null, children, null);
    }

    /**
     * (id, parentId, label) 평면 목록 → 트리. DB 의 계층 테이블(메뉴·조직·카테고리)을 한 번에 읽었을 때 쓴다.
     * 입력 순서를 형제 순서로 유지한다. 부모가 목록에 없으면 최상위.
     */
    public static <T> List<TreeNode> build(List<T> rows, java.util.function.Function<T, String> id,
                                           java.util.function.Function<T, String> parentId,
                                           java.util.function.Function<T, String> label) {
        java.util.Map<String, List<T>> byParent = new java.util.LinkedHashMap<>();
        java.util.Set<String> ids = new java.util.HashSet<>();
        rows.forEach(r -> ids.add(id.apply(r)));
        for (T row : rows) {
            String p = parentId.apply(row);
            byParent.computeIfAbsent(p != null && ids.contains(p) ? p : "", k -> new java.util.ArrayList<>()).add(row);
        }
        return children("", byParent, id, label, new java.util.HashSet<>());
    }

    private static <T> List<TreeNode> children(String parent, java.util.Map<String, List<T>> byParent,
                                               java.util.function.Function<T, String> id,
                                               java.util.function.Function<T, String> label,
                                               java.util.Set<String> visiting) {
        List<TreeNode> list = new java.util.ArrayList<>();
        for (T row : byParent.getOrDefault(parent, List.of())) {
            String key = id.apply(row);
            if (!visiting.add(key)) {
                throw new IllegalStateException("트리 데이터에 순환 참조: " + key);
            }
            List<TreeNode> kids = children(key, byParent, id, label, visiting);
            list.add(kids.isEmpty() ? leaf(key, label.apply(row), null) : branch(key, label.apply(row), kids));
        }
        return list;
    }
}
