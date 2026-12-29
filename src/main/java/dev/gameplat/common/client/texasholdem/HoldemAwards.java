package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.showdown.PoolComparison;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemSettlementText.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;
import static dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion.ease;

/** 亮牌框内逐池讲解，退款可先于补牌，此时不读取整手结果。 */
final class HoldemAwards {
    static final int HEIGHT = 158;
    private final HoldemShowdown hud;
    private final GuiGraphics g;
    private final HoldemSettlementText info;
    private final HoldemView view;
    private final int age;

    HoldemAwards(HoldemShowdown hud) {
        this.hud = hud;
        g = hud.g;
        info = hud.info;
        view = hud.state.view();
        age = hud.motion.afterBet();
    }

    static String seatLabel(HoldemState state, HoldemView.Seat seat) {
        return (seat.chairIndex() + 1) + " " + HoldemRing.scoreName(state, seat.seatId());
    }

    static boolean winner(HoldemView view, int pool, int seat) {
        return pool >= 0 && view.result().orElseThrow().pools().get(pool).pot().awards().containsKey(seat);
    }

    static int height(int index) { return index <= 0 ? 134 : index <= 3 ? 150 : HEIGHT; }

    void draw(boolean refund, int index) {
        int h = height(index);
        hud.background(110, 16, h + Math.round((299 - h) * hud.motion.height()));
        if (hud.motion.fold()) {
            fold();
            return;
        }
        layer(g, hud.entering() * hud.motion.clear(), 0, () -> {
            if (refund) refund();
            else explain(index);
        });
        if (hud.motion.opening() >= 0 && index >= 0) {
            new HoldemComparison(hud, index).assemble();
        }
    }

    private void title(Component text) {
        hud.label(hud.state.paused() ? text("paused") : text, 320, 33, 370, 1.48f, GOLD);
    }

    private void refund() {
        var frame = hud.frame;
        int id = frame.refundSeat(), back = frame.refundAmount();
        var name = id == hud.state.self() ? t("you") : Component.literal(HoldemRing.scoreName(hud.state, id));
        int matched = info == null ? seat(view, id).invested() : info.result.changes().get(id).invested() - back;
        title(t("return_to", num(back), name));
        int[] amounts = {matched + back, matched, back};
        Component[] labels = {t("stake_of", name), t("covered"), t("back")};
        for (int i = 0; i < 3; i++) {
            int x = 195 + i * 125;
            g.fill(x - 59, 51, x + 59, 109, i == 2 ? JADE : INK);
            hud.label(labels[i], x, 62, 106, 1.14f, i == 2 ? MINT : DIM);
            HoldemSettlement.chips(g, x - 33, 102, i == 0 ? 5 : 3);
            hud.label(Component.literal(num(amounts[i])), x + 17, 90, 64, 1.55f, i == 2 ? MINT : CREAM);
        }
        hud.label(t("return_explain", num(back)), 320, 129, 378, 1.16f, GOLD);
    }

    private void fold() {
        int id = info.comparisons.get(0).winner();
        // 标题先随原框出现。退款、收池和派彩期间只替换底行，整框到结算时才继续展开。
        float clear = hud.motion.clear();
        layer(g, hud.foldTitle() * clear, 0, () -> title(t("fold_win", info.who(id))));
        float body = hud.entering() * clear;
        layer(g, body, 0, () -> {
            HoldemSettlement.chips(g, 291, 96, 5);
            HoldemSettlement.chips(g, 315, 99, 3);
            hud.label(info.poolTitle(0), 373, 81, 88, 1.5f, GOLD);
        });
        int paid = age - info.result.payoutStartMillis(0);
        if (paid < 0) {
            var note = t(id == hud.state.self() ? "no_show" : "alone");
            layer(g, body * ease(-paid, 120), 0, () -> hud.label(note, 320, 130, 368, 1.12f, CREAM));
        } else {
            layer(g, body * ease(paid, 120), 0, () -> payment(0));
        }
    }

    private void explain(int index) {
        var time = info.result.timing(index);
        var plan = info.comparisons.get(index);
        if (age < time.pickStart() || plan.seats().size() == 1) {
            eligibility(index, plan, age - time.eligibilityStart());
        } else if (time.splitStart() < time.payoutStart() && age >= time.splitStart()) {
            split(index, plan, age - time.splitStart());
        } else {
            var compare = new HoldemComparison(hud, index);
            if (age < time.compareStart()) compare.pick(age - time.pickStart());
            else compare.compare(age - time.compareStart(), age < time.payoutStart());
        }
        if (age >= time.payoutStart()) payment(index);
        if (index > 0) ledger(index);
    }

    private void eligibility(int index, PoolComparison plan, int ms) {
        var pot = plan.pot();
        boolean sole = pot.eligible().size() == 1;
        title(sole ? t("only", info.poolTitle(index), info.who(plan.winner()))
                : t("contest", info.poolTitle(index), pot.eligible().size()));
        int width = 392 / view.seats().size();
        int folded = 0;
        for (int i = 0; i < view.seats().size(); i++) {
            var row = view.seats().get(i);
            int id = row.seatId();
            boolean live = pot.eligible().contains(id);
            int x = 320 + (2 * i + 1 - view.seats().size()) * width / 2;
            int span = width - 5;
            g.fill(x - span / 2, 48, x + span / 2, 119, live ? JADE : INK);
            int w = Math.round(ease(ms - i * 55, 380) * span * .5f);
            if (live) g.fill(x - w, 48, x + w, 50, MINT);
            var name = id == hud.state.self() ? t("you") : Component.literal(seatLabel(hud.state, row));
            hud.label(name, x, 59, span - 4, 1.12f, live ? CREAM : DIM);
            var cards = view.showdown().get(id);
            int piece = plan.contribution(info.result.changes().get(id));
            if (cards == null) {
                folded += piece;
                hud.label(t("folded_seat"), x, 81, span - 4, 1, DIM);
            } else {
                int size = width < 60 ? 15 : 18;
                for (int j = 0; j < 2; j++) hud.card(cards.get(j), x + (j * 2 - 1) * (size + 3) / 2f,
                        81, size, 1, false, live ? 0 : 1);
            }
            hud.label(t("in_pool", num(piece)), x, 101, span - 3, 1, live ? CREAM : DIM);
            hud.label(t(live ? "eligible" : cards == null ? "out" : "short"), x, 112, span - 3, 1, live ? MINT : DIM);
        }
        if (hud.frame.pool() == index) return;
        Component note = sole ? t("alone") : folded > 0 ? t("dead", num(plan.cap() - plan.floor()), num(folded))
                : index > 0 ? t("above", num(plan.floor()), num(plan.cap() - plan.floor()))
                : t("each_put", num(plan.cap()));
        hud.label(note, 320, 133, 378, 1.12f, GOLD);
    }

    private void split(int index, PoolComparison plan, int ms) {
        var pot = plan.pot();
        int n = pot.awards().size(), share = pot.amount() / n;
        title(t("share_pool", info.poolTitle(index), n, num(share)));
        float open = ease(ms - 110, 590), flight = ease(ms - 1050, 720);
        int i = 0;
        for (var entry : pot.awards().entrySet()) {
            int x = 320 + (2 * i++ + 1 - n) * 188 / n;
            int target = Math.round(320 + (x - 320) * open);
            boolean extra = entry.getValue() > share;
            HoldemSettlement.chips(g, target, 84, 4);
            if (extra && ms >= 700) {
                HoldemSettlement.chips(g, Math.round(320 + (x - 320) * flight),
                        Math.round(62 - 5 * (float) Math.sin(Math.PI * flight)), 1);
            }
            hud.label(t("gets", info.who(entry.getKey()), num(flight == 1 ? entry.getValue() : share)),
                    x, 96, 374 / n - 4, 1.15f, extra && flight == 1 ? GOLD : MINT);
        }
        hud.label(t("order", info.who(view.dealer())), 320, 114, 380, 1.08f, CREAM);
        if (hud.frame.pool() != index) {
            hud.label(oddChips(pot.amount() % n, recipients(index, true)), 320, 133, 380, 1.16f, GOLD);
        }
    }

    private Component recipients(int index, boolean extraOnly) {
        var pot = info.comparisons.get(index).pot();
        var text = Component.empty();
        for (var entry : pot.awards().entrySet()) {
            if (extraOnly && entry.getValue() <= pot.amount() / pot.awards().size()) continue;
            if (!text.getSiblings().isEmpty()) text.append("  ·  ");
            var name = info.who(entry.getKey());
            text.append(extraOnly ? name : t("gets", name, num(entry.getValue())));
        }
        return text;
    }

    private void payment(int index) {
        var frame = hud.frame;
        var chips = HoldemFelt.Chips.at(view, frame.pool(), frame.payout(), 0);
        var winners = info.comparisons.get(index).pot().awards();
        int n = winners.size(), i = 0;
        g.fill(123, 122, 517, 143, JADE);
        for (var entry : winners.entrySet()) {
            int id = entry.getKey();
            int x = 320 + (2 * i++ + 1 - n) * 195 / n;
            int balance = chips.balance(seat(view, id), frame);
            var amount = t("income", info.who(id), num(entry.getValue()), num(balance));
            if (n <= 3) hud.label(amount, x, 132, 386 / n, 1.12f, MINT);
            else {
                hud.label(t("gets", info.who(id), num(entry.getValue())), x, 127, 382 / n, 1, MINT);
                hud.label(t("now", num(balance)), x, 137, 382 / n, 1, CREAM);
            }
        }
    }

    private void ledger(int count) {
        int columns = count > 3 ? (count + 1) / 2 : count;
        for (int i = 0; i < count; i++) {
            var plan = info.comparisons.get(i);
            var reason = plan.seats().size() == 1 ? t("alone_short") : info.handType(plan.winner());
            int x = 320 + (2 * (i % columns) + 1 - columns) * 195 / columns;
            int y = count > 3 ? 151 + (i / columns) * 10 : 153;
            // 三列时避免重复列出整池金额和独赢家所得，仍保留每池的胜因。
            var line = columns < 3 ? t("paid_pool", info.poolTitle(i), reason, recipients(i, false))
                    : plan.pot().awards().size() == 1
                    ? t("paid_one", shortPool(i), reason, info.who(plan.winner()), num(plan.pot().amount()))
                    : t("paid_brief", shortPool(i), reason, recipients(i, false));
            hud.label(line, x, y, 380 / columns, 1, DIM);
        }
    }
}
