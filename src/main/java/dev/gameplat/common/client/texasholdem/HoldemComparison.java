package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.showdown.CardFlight;
import dev.gameplat.common.client.texasholdem.showdown.PoolComparison;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;

import static dev.gameplat.common.client.texasholdem.HoldemHud.text;
import static dev.gameplat.common.client.texasholdem.HoldemSettlementText.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;
import static dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion.ease;

/** 取牌、按牌力排序、同点扫过和第一处差异。牌型顺序由引擎给出。 */
final class HoldemComparison {
    private final HoldemShowdown hud;
    private final GuiGraphics g;
    private final HoldemSettlementText info;
    private final PoolComparison plan;
    private final int index;

    HoldemComparison(HoldemShowdown hud, int index) {
        this.hud = hud;
        this.g = hud.g;
        info = hud.info;
        this.index = index;
        plan = info.comparisons.get(index);
    }

    private void title(Component label) {
        hud.label(hud.state.paused() ? text("paused") : label, 320, 33, 376, 1.43f, GOLD);
    }

    private boolean used(int id, HoldemCard card) { return info.hand(id).cards().contains(card); }

    private static int side(int row) { return row == 0 ? 170 : 470; }
    private static int center(int row) { return row == 0 ? 219 : 421; }
    private static int slot(int row, int j) { return center(row) + (j - 2) * 36; }

    void pick(int age) {
        float fade = ease(age, 340);
        title(t("choose", info.poolTitle(index)));
        int n = plan.seats().size();
        int[] counts = new int[n];
        for (int i = 0; i < n; i++) {
            int id = plan.seats().get(i);
            var pair = info.view.showdown().get(id);
            int rows = (n + 1 - i % 2) / 2;
            int x = side(i % 2), step = 78 / rows;
            int y = 86 + (2 * (i / 2) + 1 - rows) * step / 2;
            boolean compact = rows > 1, me = id == hud.state.self();
            int size = compact ? Math.min(21, (step - 4) * 2 / 3) : 27;
            g.fill(x - 47, y - step / 2 + 1, x + 47, y + step / 2, me ? JADE : INK);
            for (int j = 0; j < 2; j++) {
                var card = pair.get(j);
                boolean used = used(id, card);
                if (used) counts[i]++;
                int cx = compact ? x - 44 + size / 2 + j * (size + 2) : x - 16 + j * 32;
                hud.card(card, cx, y, size, 1, used, used ? 0 : fade);
            }
            hud.label(info.who(id), compact ? x + size + 1 : x, compact ? y - 5 : 57,
                    compact ? 86 - 2 * size : 86, 1.1f, me ? MINT : CREAM);
            hud.label(info.handType(id), compact ? x + size + 1 : x, compact ? y + 5 : 115,
                    compact ? 86 - 2 * size : 86, 1, CREAM);
        }
        hud.label(t("board"), 320, 56, 160, 1.12f, DIM);
        for (int j = 0; j < 5; j++) {
            var card = info.view.board().get(j);
            boolean used = plan.seats().stream().anyMatch(id -> used(id, card));
            hud.card(card, 256 + 32 * j, 86, 30, 1, false, used ? 0 : fade);
        }
        hud.label(t("gold_cards"), 320, 116, 158, 1, GOLD);
        var note = n > 2 ? t("five_only") : counts[0] + counts[1] == 0 ? t("board_only")
                : t("used_count", info.who(plan.seats().get(0)), counts[0], info.who(plan.seats().get(1)), counts[1]);
        hud.label(note, 320, 134, 382, 1.12f, MINT);
    }

    void compare(int age, boolean explain) {
        boolean done = age >= plan.decision();
        title(!done ? t("checking", info.poolTitle(index)) : plan.first() == 5
                ? t("tie_pool", info.poolTitle(index), plan.seats().size())
                : t("wins_pool", info.who(plan.winner()), info.poolTitle(index)));
        if (plan.seats().size() > 2) many(age);
        else for (int row = 0; row < 2; row++) pair(row, age, done);
        if (explain) hud.label(done ? reason() : prompt(), 320, 133, 380, 1.14f, done ? MINT : GOLD);
    }

    private void pair(int row, int age, boolean done) {
        int x = center(row), id = plan.seats().get(row);
        boolean win = plan.pot().awards().containsKey(id);
        int accent = win ? MINT : ERROR;
        g.fill(x - 96, 46, x + 96, 120, win && done ? JADE : INK);
        hud.label(t("show_hand", info.who(id), info.handType(id)), x, 55, 180, 1.13f, done ? accent : CREAM);
        for (int j = 0; j < 5; j++) {
            var card = info.hand(id).cards().get(j);
            int slot = slot(row, j), b = info.view.board().indexOf(card);
            int start = b >= 0 ? 256 + b * 32 : side(row) - 16 + info.view.showdown().get(id).indexOf(card) * 32;
            int elapsed = age - plan.scan(j);
            float move = ease(age - j * 12, 290);
            boolean same = j < plan.first(), diff = j == plan.first();
            float pulse = same ? (float) Math.sin(Math.PI * ease(elapsed, 245)) : 0;
            float lift = diff ? ease(age - plan.decision(), 200) : 0;
            int px = Math.round(start + (slot - start) * move);
            int py = Math.round(86 + 6 * move - 3 * lift - 2 * pulse + (row == 0 ? 4 : -3) * (float) Math.sin(Math.PI * move));
            if (same || diff && done) {
                g.fill(slot - 14, 116, slot + 14, 118, LINE);
                float line = same ? ease(elapsed, 195) : lift;
                g.fill(slot - 14, 116, slot - 14 + Math.round(28 * line), 118, same ? MINT : accent);
            }
            if (pulse > 0.1 || lift > 0) g.renderOutline(px - 17, py - 24, 34, 48, same ? MINT : accent);
            if (hud.motion.opening() >= 0 && id == info.cards.winner()) continue;
            int source = b >= 0 ? 30 : 27;
            hud.card(card, px, py, source + (28 - source) * move, 1, b < 0, 0);
        }
    }

    private record TiedRow(int x, int y, int size, int step) {
        static TiedRow at(int n, int row) {
            int columns = n <= 4 ? n : (n + 1) / 2;
            int step = 392 / columns;
            return new TiedRow(320 + (2 * (row % columns) + 1 - columns) * step / 2,
                    n <= 4 ? 91 : 69 + row / columns * 36, n <= 4 ? (step - 14) / 5 : 14, step);
        }
        int slot(int j) { return x + (j - 2) * (size + 2); }
    }

    private void many(int age) {
        for (int row = 0; row < plan.seats().size(); row++) {
            int id = plan.seats().get(row);
            var r = TiedRow.at(plan.seats().size(), row);
            hud.label(t("show_hand", info.who(id), info.handType(id)), r.x, r.y - r.size * 3 / 4 - 7,
                    r.step - 6, 1, MINT);
            if (hud.motion.opening() >= 0 && id == info.cards.winner()) continue;
            for (int j = 0; j < 5; j++) {
                var card = info.hand(id).cards().get(j);
                int cx = r.slot(j);
                hud.card(card, cx, r.y, r.size, 1, !info.view.board().contains(card), 0);
                int end = r.y + r.size * 3 / 4 + 1;
                if (age >= plan.scan(j)) g.fill(cx - r.size / 2, end, cx + r.size / 2, end + 1, MINT);
            }
        }
    }

    private Component prompt() {
        if (plan.first() == 5) return t("no_suit");
        if (plan.first() < 0) return t("type_first");
        return t("order_" + info.hand(plan.winner()).category().name().toLowerCase(Locale.ROOT));
    }

    private Component reason() {
        int winner = plan.winner(), other = plan.other();
        if (plan.first() == 5) {
            if (plan.seats().size() == 2) {
                var a = info.unused(winner);
                var b = info.unused(other);
                if (a.size() == 1 && b.size() == 1 && a.get(0).rank() != b.get(0).rank()) {
                    return t("unused", info.handType(winner), point(a.get(0)), point(b.get(0)));
                }
            }
            return t("no_suit");
        }
        if (plan.first() < 0) return t("beats", info.who(winner), info.handType(winner), info.who(other), info.handType(other));
        var a = info.hand(winner);
        var b = info.hand(other);
        String top = point(a.cards().get(plan.first())), low = point(b.cards().get(plan.first()));
        if ((b.category() == BestFive.Category.STRAIGHT
                || b.category() == BestFive.Category.STRAIGHT_FLUSH)
                && low.equals("5")) return t("wheel", top);
        return t(plan.first() == 4 ? "last_card" : "difference", category(a), info.who(winner), top, info.who(other), low);
    }

    // 末池仍展示主池赢家时，必须从屏幕上这排牌起飞。否则由最初的公共牌与底牌位接回主池。
    void assemble() {
        int row = plan.seats().indexOf(info.cards.winner());
        boolean ordered = row >= 0 && plan.seats().size() > 1 && plan.pot().amount() % plan.pot().awards().size() == 0;
        float alpha = ordered ? 1 : ease(hud.motion.opening(), 150);
        layer(g, alpha, 0, () -> {
            float p = hud.motion.assemble();
            int j = 0;
            for (var move : info.cards.moves()) {
                var path = move.path();
                if (ordered && plan.seats().size() == 2) {
                    path = CardFlight.straight(slot(row, j), j == plan.first() ? 89 : 92, 28, j, path.hole(), 0);
                } else if (ordered) {
                    var r = TiedRow.at(plan.seats().size(), row);
                    path = CardFlight.straight(r.slot(j), r.y, r.size, j, path.hole(), 0);
                }
                hud.card(move.card(), path.x(p), path.y(p), path.size(p), 1, path.hole(), 0);
                j++;
            }
        });
    }
}
