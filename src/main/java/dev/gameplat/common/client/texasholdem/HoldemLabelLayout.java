package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/** 只在本桌这一帧内排布桌面文字。占位使用 GUI 单位，返回位移使用朝向镜头的字体坐标。 */
final class HoldemLabelLayout {
    record Box(float left, float top, float right, float bottom) {
        float width() { return right - left; }
        float height() { return bottom - top; }

        boolean intersects(Box other) {
            return right > other.left && left < other.right && bottom > other.top && top < other.bottom;
        }

        Box move(float dx, float dy) {
            return new Box(left + dx, top + dy, right + dx, bottom + dy);
        }
    }

    record Offset(float x, float y, float scale) {}
    private static final Offset FIXED = new Offset(0, 0, 1);
    private final List<Box> occupied = new ArrayList<>();
    private final float width, height;
    private Box editor, side;
    private int hintHeight;

    HoldemLabelLayout(float width, float height) {
        this.width = width;
        this.height = height;
    }

    void table(HoldemLayout layout, HoldemState state, int rows) {
        int ring = layout.ringLimit();
        occupied.add(new Box(0, 0, ring, ring));
        int boardEnd = state.view().board().isEmpty() ? TableHud.TOP + HoldemLayout.CARDS_TOP : layout.boardBottom();
        occupied.add(new Box(layout.boardLeft(), 0, layout.boardRight() + 2, boardEnd + 2));
        int caption = layout.captionWidth() / 2;
        occupied.add(new Box(layout.width() / 2 - caption, boardEnd, layout.width() / 2 + caption + 2,
                boardEnd + HoldemLayout.CAPTION_HEIGHT + 2));
        if (side == null && rows > 0) {
            var box = HoldemFeedback.historyBox(layout);
            if (box.visible(rows)) {
                side = new Box(box.left(), box.top(), width, box.top() + box.height(rows) + 2);
                occupied.add(side);
            }
        }
    }

    void controls(HoldemLayout layout, HoldemState state, boolean editing, boolean guide, boolean hint) {
        int mid = layout.width() / 2;
        if (state.canResume()) {
            int top = layout.height() / 2;
            occupied.add(new Box(mid - 58, top, mid + 58, top + 22));
            return;
        }
        if (guide) {
            var b = HoldemGuide.Bounds.fit(layout, editing);
            int end = b.compact() ? b.y() + 39 : b.y() + Math.round(HoldemGuide.EXPANDED_HEIGHT * b.scale());
            side = new Box(b.x(), b.y(), width, end + 2);
            occupied.add(side);
        }
        if (state.decision().isEmpty()) return;
        if (editing) {
            int top = layout.editorTop();
            boolean above = hint && HoldemHelp.shortcutAbove(layout, state.view().board().isEmpty());
            editor = new Box(layout.editorLeft() - 4, top - (above ? 24 : 0),
                    layout.editorLeft() + layout.editorSpan() + 6, top + 97);
            occupied.add(editor);
        } else {
            int top = layout.actionY() - HoldemHelp.actionHeight(state.view(), state.decision().orElseThrow());
            hintHeight = hint ? HoldemHelp.HINT_HEIGHT : 0;
            occupied.add(new Box(mid - 127, top - hintHeight, mid + 129, layout.actionY() + 25));
        }
    }

    // Font.drawInBatch 的底色左右各多一格，上下从 -5 到 5。矩阵已包含相机、桌朝向和字号。
    Box project(Matrix4fc clip, int textWidth) {
        float half = textWidth * .5f + 1;
        float left = width, top = height, right = 0, bottom = 0;
        var p = new Vector4f();
        for (int i = 0; i < 4; i++) {
            p.set((i & 1) == 0 ? -half : half, i < 2 ? -5 : 5, 0, 1).mul(clip);
            if (!p.isFinite() || p.w <= 0) return null;
            float x = (1 + p.x / p.w) * width * .5f;
            float y = (1 - p.y / p.w) * height * .5f;
            if (x < 0 || x > width || y < 0 || y > height) return null;
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
        }
        return right > left && bottom > top ? new Box(left, top, right, bottom) : null;
    }

    Offset place(Matrix4fc clip, int textWidth) {
        var source = project(clip, textWidth);
        if (source == null) return FIXED;
        // 金额栏和侧栏之间只剩一条窄缝时，先等比适配文字，保持相邻两堆筹码的上下顺序。
        float scale = 1;
        if (editor != null && side != null && source.right > editor.right && source.left < side.left
                && source.bottom > Math.max(editor.top, side.top) && source.top < side.bottom) {
            float available = side.left - editor.right - 1.5f;
            scale = Math.max(.7f, Math.min(1, available / source.width()));
        }
        float insetX = (1 - scale) * source.width() / 2;
        float insetY = (1 - scale) * source.height() / 2;
        var target = fit(new Box(source.left + insetX, source.top + insetY,
                source.right - insetX, source.bottom - insetY));
        if (target == null) return null;
        occupied.add(target);
        return new Offset((target.left - source.left - insetX) * (textWidth + 2) / source.width(),
                (target.top - source.top - insetY) * 10 / source.height(), scale);
    }

    private boolean clear(Box box) {
        for (var other : occupied) if (box.intersects(other)) return false;
        return true;
    }

    // 在相邻边缘间找最近的空位。只向两侧或上方让位，避免向下压住自己的筹码。
    Box fit(Box source) {
        if (clear(source)) return source;
        float line = source.height();
        float gap = Math.min(1, line * .06f);
        Box best = null;
        float cost = Float.POSITIVE_INFINITY;
        for (int i = -1; i < occupied.size(); i++) {
            float dy = i < 0 ? 0 : occupied.get(i).top - gap - source.bottom;
            if (dy > 0 || dy < -3.5f * line - hintHeight || source.top + dy < 0) continue;
            for (int j = -1; j < occupied.size() * 2; j++) {
                float dx = 0;
                if (j >= 0) {
                    Box edge = occupied.get(j / 2);
                    dx = j % 2 == 0 ? edge.right + gap - source.left : edge.left - gap - source.right;
                }
                // 离锚点太远会像别人的投入。无处放置时保留实体和界面信息，不露出半个数字。
                if (Math.abs(dx) > 2.5f * line || source.left + dx < 0 || source.right + dx > width) continue;
                // 同侧相邻席位优先向桌心横向错开，避免上下排列像同一人的标记。
                boolean outward = dx * (source.left + source.right - width) > 0;
                float distance = dx * dx * (outward ? 2 : 1) + 2.5f * dy * dy;
                if (distance >= cost) continue;
                var candidate = source.move(dx, dy);
                if (clear(candidate)) {
                    best = candidate;
                    cost = distance;
                }
            }
        }
        return best;
    }
}
