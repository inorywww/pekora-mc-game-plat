package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.guide.GuideHands;
import dev.gameplat.common.client.texasholdem.guide.GuideLayout;
import dev.gameplat.common.client.texasholdem.guide.GuideLayout.Target;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.ButtonStyle.*;

/** 准备房的本地阅读状态。开局、准备和战绩仍由原房间处理。 */
public final class HoldemRoomGuide {
    private static final List<String> ACTIONS = List.of("check", "bet", "call", "raise", "fold", "all_in");
    private static final List<String> STEPS = List.of("blind", "deal", "board", "pot", "end");
    private static boolean introduced;
    private int page;

    /** 每次启动只引导一次，直接准备或收起房间也算略过。 */
    public static void skip() { introduced = true; }

    public void open(boolean ranks) {
        skip();
        page = ranks ? 5 : 1;
    }

    public boolean close() {
        if (page == 0) return false;
        page = 0;
        return true;
    }

    public boolean click(GuideLayout layout, double x, double y) {
        switch (layout.target(page, x, y)) {
            case NONE -> { return false; }
            case BACK -> page--;
            case NEXT -> page = page == 4 ? 0 : page + 1;
            case CLOSE -> close();
            case PANEL -> { }
        }
        return true;
    }

    private static Component t(String key, Object... args) {
        return text("guide." + key, args);
    }

    public static void header(GuiGraphics g, Font font, int x, int y, int width, int height,
                              Component title, Component count,
                              boolean intro, boolean ranks) {
        panel(g, x, y, width, height);
        label(g, font, title, x + width / 4, y + 7, width / 2 - 12, GOLD);
        label(g, font, count, x + 3 * width / 4, y + 7, width / 2 - 12, CREAM);
        int span = width / 2 - 10;
        (introduced ? SECONDARY : SELECTED).draw(g, font, t("intro"), x + 8, y + 19, span, true, intro);
        SECONDARY.draw(g, font, t("ranks"), x + width / 2 + 2, y + 19, span, true, ranks);
    }

    public static void action(GuiGraphics g, Font font, Component label, int x, int y, int width,
                              boolean primary, boolean enabled, boolean hover) {
        (primary ? PRIMARY : SECONDARY).draw(g, font, label, x, y, width, enabled, hover);
    }

    public void draw(GuiGraphics g, Font font, GuideLayout layout, int players, int roomLeft, int roomTop,
                     double mx, double my) {
        if (page == 0) {
            if (!introduced && roomLeft > 222) {
                panel(g, roomLeft - 220, roomTop + 7, 211, 44);
                label(g, font, t("first"), roomLeft - 115, roomTop + 16, 193, GOLD);
                label(g, font, t("optional"), roomLeft - 115, roomTop + 32, 193, CREAM);
            }
            return;
        }
        var hover = layout.target(page, mx, my);
        g.pose().pushPose();
        // 房间的带阴影文字比同层底色略靠前。两种弹窗连同底色一起抬高，避免小窗重叠时透字。
        g.pose().translate(layout.left(), layout.top(), 20);
        g.pose().scale(layout.scale(), layout.scale(), 1);
        panel(g, 0, 0, GuideLayout.WIDTH, GuideLayout.HEIGHT);
        label(g, font, t(page == 5 ? "ranks" : "intro"), 66, 15, 106, GOLD);
        g.fill(16, 34, 412, 35, LINE);
        if (page == 5) {
            label(g, font, t("order"), 272, 15, 268, DIM);
            ranks(g, font);
            SECONDARY.draw(g, font, t("back"), 159, 271, 110, true, hover == Target.CLOSE);
        } else {
            label(g, font, Component.literal(page + " / 4"), 214, 15, 80, DIM);
            SECONDARY.draw(g, font, t("skip"), 344, 9, 68, true, hover == Target.CLOSE);
            title(g, font, t("page." + page));
            switch (page) {
                case 1 -> winning(g, font);
                case 2 -> cards(g, font);
                case 3 -> actions(g, font);
                case 4 -> flow(g, font, players);
            }
            g.fill(16, 262, 412, 263, LINE);
            SECONDARY.draw(g, font, t(page == 1 ? "back" : "prev"), 16, 271, 92, true, hover == Target.BACK);
            PRIMARY.draw(g, font, t(page == 4 ? "done" : "next"), 320, 271, 92, true, hover == Target.NEXT);
            for (int i = 1; i <= 4; i++) {
                int center = 164 + i * 20, size = i == page ? 3 : 2;
                g.fill(center - size, 281 - size, center + size, 281 + size, i == page ? GOLD : LINE);
            }
        }
        g.pose().popPose();
    }

    private static void title(GuiGraphics g, Font font, Component message) {
        g.pose().pushPose();
        g.pose().translate(214, 50, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        label(g, font, message, 0, 0, 254, CREAM);
        g.pose().popPose();
    }

    private static void row(GuiGraphics g, List<HoldemCard> cards, int mid, int y, int width) {
        int left = mid - (cards.size() * (width + 2) - 2) / 2;
        for (int i = 0; i < cards.size(); i++) card(g, cards.get(i), left + i * (width + 2), y, width);
    }

    private static void winning(GuiGraphics g, Font font) {
        for (int i = 0; i < 2; i++) {
            int mid = 114 + 200 * i;
            g.fill(mid - 96, 84, mid + 96, 244, INK);
            label(g, font, t("win." + i), mid, 101, 180, GOLD);
            label(g, font, t("win." + i + ".how"), mid, 199, 180, CREAM);
            label(g, font, t("win." + i + ".why"), mid, 220, 180, MINT);
        }
        for (int x : new int[]{44, 66, 142, 164}) face(g, "back", x, 137, 20);
        for (int i = 0; i < 5; i++) {
            int y = 161 - i * 6;
            g.fill(99, y, 129, y + 6, TRIM);
            g.fill(102, y + 1, 126, y + 5, 0xFFAA4737);
        }
        row(g, GuideHands.EXAMPLES.get(4), 314, 129, 30);
    }

    private static void cards(GuiGraphics g, Font font) {
        label(g, font, t("public"), 132, 96, 218, DIM);
        label(g, font, t("private"), 331, 96, 152, GOLD);
        row(g, GuideHands.BOARD, 132, 120, 40);
        row(g, GuideHands.HOLE, 331, 120, 40);
        g.fill(28, 186, 194, 188, MINT);
        g.fill(290, 186, 330, 188, MINT);
        label(g, font, t("example"), 214, 209, 385, MINT);
        label(g, font, t("choice"), 214, 235, 385, CREAM);
    }

    private static void actions(GuiGraphics g, Font font) {
        for (int i = 0; i < ACTIONS.size(); i++) {
            int mid = 114 + i % 2 * 200, y = 78 + i / 2 * 52;
            String key = ACTIONS.get(i);
            g.fill(mid - 96, y, mid + 96, y + 46, INK);
            label(g, font, i == 2 || i == 5 ? t(key) : text(key), mid, y + 8, 180, GOLD);
            label(g, font, t("do." + key), mid, y + 27, 180, CREAM);
        }
        label(g, font, t("legal"), 214, 242, 386, MINT);
    }

    private static void flow(GuiGraphics g, Font font, int players) {
        int limit = players * 2;
        label(g, font, players < 2 ? t("minimum") : t("length", players, limit), 214, 83, 392, MINT);
        for (int i = 0; i < STEPS.size(); i++) {
            int y = 119 + i * 28;
            String key = STEPS.get(i);
            if (i == 0 && players == 2) key = "heads";
            if (i == 4 && players < 2) key = "limit";
            g.fill(20, y + 2, 25, y + 7, TRIM);
            label(g, font, t("step." + STEPS.get(i)), 74, y, 83, GOLD);
            label(g, font, t("flow." + key, limit), 262, y, 280, CREAM);
        }
    }

    private static void ranks(GuiGraphics g, Font font) {
        var categories = BestFive.Category.values();
        for (int i = 0; i < categories.length; i++) {
            String key = categories[categories.length - i - 1].name().toLowerCase(Locale.ROOT);
            int y = 50 + i * 25;
            if (i % 2 == 0) g.fill(12, y - 12, 416, y + 12, INK);
            label(g, font, Component.literal("0" + (i + 1)), 32, y - 4, 25, DIM);
            label(g, font, text("best." + key), 82, y - 4, 72, GOLD);
            row(g, GuideHands.EXAMPLES.get(i), 168, y - 10, 14);
            label(g, font, t("rank." + key), 315, y - 4, 188, CREAM);
        }
    }
}
