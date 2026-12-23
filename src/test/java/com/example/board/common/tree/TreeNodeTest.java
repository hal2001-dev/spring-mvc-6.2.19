package com.example.board.common.tree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class TreeNodeTest {

    record Row(String id, String parent, String name) {
    }

    @Test
    void 평면목록을_순서대로_트리로() {
        List<TreeNode> tree = TreeNode.build(List.of(
                new Row("1", null, "A"), new Row("11", "1", "A-1"), new Row("2", null, "B"),
                new Row("111", "11", "A-1-1"), new Row("12", "1", "A-2"), new Row("9", "없는부모", "고아")),
                Row::id, Row::parent, Row::name);

        assertThat(tree).extracting(TreeNode::label).containsExactly("A", "B", "고아");
        TreeNode a = tree.get(0);
        assertThat(a.leaf()).isFalse();
        assertThat(a.children()).extracting(TreeNode::label).containsExactly("A-1", "A-2");
        assertThat(a.children().get(0).children()).extracting(TreeNode::label).containsExactly("A-1-1");
        assertThat(tree.get(1).leaf()).isTrue();
    }

    @Test
    void 순환참조는_오류() {
        // 1 → 2 → 1 : 둘 다 부모가 목록에 있으므로 최상위가 없고 서로를 가리킨다 → 결과에 안 나오거나 오류.
        // 최상위에서 닿지 않는 순환은 결과에서 빠진다. 자기 자신을 부모로 두면 오류.
        assertThat(TreeNode.build(List.of(new Row("1", "2", "A"), new Row("2", "1", "B")),
                Row::id, Row::parent, Row::name)).isEmpty();
        assertThatThrownBy(() -> TreeNode.build(List.of(new Row("0", null, "R"), new Row("1", "0", "A"), new Row("1", "1", "A again")),
                Row::id, Row::parent, Row::name)).isInstanceOf(IllegalStateException.class);
    }
}
