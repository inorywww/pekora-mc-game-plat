package dev.gameplat.common.client.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemHud.text;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.ButtonStyle.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 沿用 T1 的绒面、金线和切角木框。所有位置由实际操作布局提供。 */
final class HoldemStyle {
    static final int CREAM = 0xFFFFF4D9;
    static final int GOLD = 0xFFFFD277;
    static final int MINT = 0xFF8DFFCD;
    static final int DIM = 0xFFB5C7BB;
    static final int INK = 0xFF122520;
    static final int JADE = 0xFF1C5849;
    static final int TRIM = 0xFFC5995D;
    static final int LINE = 0xFF477366;
    static final int ERROR = 0xFFFFAC92;
    private static final int WOOD = 0xFF543223;
    private static final int FELT = 0xFF123C34;

    private HoldemStyle() {}

    static void layer(GuiGraphics g, float alpha, float dy, Runnable draw) {
        if (alpha <= 0) return;
        g.pose().pushPose();
        try {
            g.pose().translate(0, dy, 0);
            if (alpha < 1) g.setColor(1, 1, 1, alpha);
            draw.run();
        } finally {
            if (alpha < 1) g.setColor(1, 1, 1, 1);
            g.pose().popPose();
        }
    }

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x6608110D);
        g.fill(x + 2, y, x + w - 2, y + h, WOOD);
        g.fill(x, y + 2, x + w, y + h - 2, WOOD);
        g.renderOutline(x + 2, y + 2, w - 4, h - 4, TRIM);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, FELT);
        g.fill(x + 4, y + 4, x + w - 4, y + 5, JADE);
    }

    record ActionFace(int x, BetDecision.Action action, Component label, ButtonStyle style) {}

    static List<ActionFace> actionFaces(HoldemLayout layout, BetDecision decision) {
        var slots = HoldemInput.slots(decision);
        var faces = new ArrayList<ActionFace>(3);
        if (slots.left() != null) faces.add(new ActionFace(layout.actionX(0, slots), FOLD, text("fold"), SECONDARY));
        boolean all = slots.middle() == ALL_IN;
        Component label = slots.middle() == CHECK ? text("check")
                : text(all ? "all_in_call" : "call", decision.amounts().callCost());
        faces.add(new ActionFace(layout.actionX(1, slots), slots.middle(), label, all ? DANGER : PRIMARY));
        if (slots.right() != null) {
            all = slots.right() == ALL_IN;
            label = all ? text("all_in", decision.amounts().allInTo()) : text(slots.right() == BET ? "bet" : "raise");
            faces.add(new ActionFace(layout.actionX(2, slots), slots.right(), label, all ? DANGER : PRIMARY));
        }
        return faces;
    }

    static void leavingActions(GuiGraphics g, Font font, HoldemLayout layout, BetDecision decision) {
        for (var face : actionFaces(layout, decision)) {
            face.style().draw(g, font, face.label(), face.x(), layout.actionY(), HoldemLayout.ACTION_WIDTH, true, false);
        }
    }

    enum ButtonStyle {
        PRIMARY(0xFF23785F), SECONDARY(JADE), BACK(WOOD), SELECTED(0xFF946326), DANGER(0xFFA44230);

        private final int color;

        ButtonStyle(int color) {
            this.color = color;
        }

        record Face(int fill, int text, int outline, int offset) {}

        Face face(boolean enabled, boolean hovered, boolean down) {
            if (!enabled) return new Face(0xFF31423E, DIM, 0, 0);
            boolean pressed = hovered && down;
            return new Face(color, CREAM, pressed ? MINT : hovered ? GOLD : 0, pressed ? 1 : 0);
        }

        void draw(GuiGraphics g, Font font, Component label, int x, int y, int w, boolean enabled, boolean hovered) {
            // 与共用按钮一样，按下只改变绘制基线，命中仍由 HoldemScreen 处理。
            var mc = Minecraft.getInstance();
            boolean down = enabled && hovered && mc.isWindowActive() && GLFW.glfwGetMouseButton(
                    mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            var face = face(enabled, hovered, down);
            int top = y + face.offset();
            g.fill(x, top, x + w, y + 20, INK);
            g.fill(x + 1, top + 1, x + w - 1, y + 18, face.fill());
            if (enabled) g.fill(x + 1, top + 1, x + w - 1, top + 2, 0x44FFFFFF);
            if (face.outline() != 0) g.renderOutline(x, top, w, y + 19 - top, face.outline());
            HoldemHud.label(g, font, label, x + w / 2, top + 5, w - 8, face.text());
        }
    }
}
