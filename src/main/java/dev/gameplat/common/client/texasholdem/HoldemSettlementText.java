package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.showdown.PoolComparison;
import dev.gameplat.common.client.texasholdem.showdown.ShowdownCards;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static dev.gameplat.common.client.texasholdem.HoldemHud.text;

/** 结算原因只使用本次下发的亮牌。弃牌者的底牌不参与推导。 */
final class HoldemSettlementText {
    final HoldemState state;
    final HoldemView view;
    final HandResult result;
    final HandResult.Change mine;
    final ShowdownCards cards;
    final List<PoolComparison> comparisons;
    final List<HoldemScores.Row> ranks;
    private final Map<Integer, BestFive> hands = new HashMap<>();

    HoldemSettlementText(HoldemState state) {
        this.state = state;
        view = state.view();
        result = view.result().orElseThrow();
        mine = result.changes().get(state.self());
        ranks = last() ? HoldemScores.rows(state) : List.of();
        view.showdown().forEach((id, cards) -> hands.put(id,
                BestFive.evaluate(Stream.concat(view.board().stream(), cards.stream()).toList())));
        cards = ShowdownCards.of(view, state.self(), hands);
        comparisons = java.util.stream.IntStream.range(0, result.pools().size())
                .mapToObj(i -> PoolComparison.of(result, i, state.self(), hands)).toList();
    }

    boolean last() { return view.score().isPresent(); }
    boolean fold() { return view.showdown().isEmpty(); }
    boolean multiple() { return result.pools().size() > 1; }

    String readyCount() {
        var ready = state.ready();
        if (ready.total() > 0) return ready.count() + "/" + ready.total();
        // 入场动画期间按钮还未开放，服务端尚未开始统计本把的准备人数。
        var drivers = state.drivers();
        long total = view.seats().stream().map(HoldemView.Seat::seatId).filter(id ->
                !drivers.computers().containsKey(id) && !drivers.maids().contains(id) && !drivers.absent().contains(id)).count();
        return "0/" + total;
    }

    Component countdown(long millis) {
        long left = Math.min(millis, result.readingMillis());
        return state.paused() ? text("paused") : t("auto", (left + 999) / 1000);
    }

    static String num(int value) { return String.format(Locale.ROOT, "%,d", value); }
    static String signed(int value) { return (value > 0 ? "+" : "") + num(value); }
    static Component t(String key, Object... args) { return text("settle." + key, args); }

    // 每位接收者只多得一枚，余数为 1 时只需交代归属。
    static Component oddChips(int count, Component recipients) {
        return count == 1 ? t("odd_one", recipients) : t("odd", count, recipients);
    }

    Component who(int id) {
        if (id == state.self()) return t("you");
        String name = HoldemRing.scoreName(state, id);
        if (name.codePointCount(0, name.length()) > 8) name = name.substring(0, name.offsetByCodePoints(0, 7)) + "…";
        return Component.literal(name);
    }

    Component winningType() {
        var type = handType(cards.winner());
        if (multiple()) return t("main_type", type);
        int count = result.pools().get(0).pot().awards().size();
        return count == 1 ? type : t(count == 2 ? "same_type" : "shared_type", type);
    }

    BestFive hand(int seat) { return hands.get(seat); }

    static Component poolName(int index) { return index == 0 ? t("main") : t("extra", index); }

    static Component shortPool(int index) { return index == 0 ? t("short_main") : t("short_extra", index); }

    Component poolTitle(int index) {
        int amount = comparisons.get(index).pot().amount();
        return multiple() ? t("pool_label", poolName(index), num(amount)) : t("pot", num(amount));
    }

    Component header() {
        Component note;
        if (last()) {
            var score = view.score().orElseThrow();
            note = t(score.reason() == MatchScore.Reason.HAND_LIMIT ? "limit"
                    : score.hands() == view.handLimit() ? "end" : "early");
        } else {
            int sum = result.pools().stream().mapToInt(p -> p.pot().amount()).sum();
            note = multiple() ? t("pots", result.pools().size(), num(sum)) : t("pot", num(sum));
        }
        return t("hand", view.handNumber(), view.handLimit(), note);
    }

    Component title() {
        var winners = result.pools().get(0).pot().awards();
        Component title;
        if (multiple()) {
            boolean splitAndWin = comparisons.size() == 2 && winners.size() > 1 && winners.containsKey(state.self())
                    && comparisons.get(1).pot().awards().size() == 1 && comparisons.get(1).winner() == state.self();
            title = t(splitAndWin ? "split_and_win" : mine.won() > 0 ? "share" : "nothing");
        } else if (winners.size() > 1) {
            if (!winners.containsKey(state.self())) title = t("others_split", winners.size());
            else if (winners.size() > 2) title = t("many_split", winners.size());
            else title = t("two_split", who(winners.keySet().stream().filter(id -> id != state.self()).findFirst().orElseThrow()));
        } else {
            int winner = winners.keySet().iterator().next();
            String key = fold() ? "fold_win" : winner == state.self() ? "win" : "lose";
            title = t(key, who(winner));
        }
        if (!last()) return title;
        int rank = ranks.stream().filter(HoldemScores.Row::self).findFirst().orElseThrow().rank();
        return t("finish", title, rank);
    }

    Component reason() {
        Component outcome = outcome();
        if (!last() || view.score().orElseThrow().reason() != MatchScore.Reason.BUST) return outcome;
        var broke = ranks.stream().filter(r -> r.balance() == 0).toList();
        return broke.size() == 1 ? t("broke", outcome, who(broke.get(0).seat().seatId())) : t("broke_many", outcome, broke.size());
    }

    private Component outcome() {
        if (fold()) {
            if (mine.refund() > 0) return t("unmatched", num(mine.invested()), num(mine.refund()));
            if (mine.won() > 0) return t("no_show");
            return mine.invested() == 0 ? t("free_fold") : t("folded", num(mine.invested()));
        }
        var first = result.pools().get(0);
        var winners = first.pot().awards();
        int winner = cards.winner();
        var best = hands.get(winner);
        if (multiple()) {
            return t(winners.size() > 1 ? "main_split" : "main_win", who(winner), type(best), result.pools().size() - 1);
        }
        if (winners.size() > 1) {
            if (winners.size() == 2) {
                int other = winners.keySet().stream().filter(id -> id != winner).findFirst().orElseThrow();
                var a = unused(winner);
                var b = unused(other);
                if (a.size() == 1 && b.size() == 1 && a.get(0).rank() != b.get(0).rank()) {
                    return t("unused", type(best), point(a.get(0)), point(b.get(0)));
                }
            }
            return t("equal", type(best));
        }
        // 本人输牌时比较自己的牌，赢家或弃牌者则比较最强对手。
        int other = comparisons.get(0).other();
        var second = hands.get(other);
        if (best.category() == second.category()) {
            for (int i = 0; i < 5; i++) {
                var a = best.cards().get(i);
                var b = second.cards().get(i);
                if (a.rank() == b.rank()) continue;
                if (i == 0) break;
                return t("difference", category(best), who(winner), point(a), who(other), point(b));
            }
        }
        return t("beats", who(winner), type(best), who(other), type(second));
    }

    List<HoldemCard> unused(int seat) {
        return view.showdown().get(seat).stream().filter(card -> !hands.get(seat).cards().contains(card)).toList();
    }

    static String point(HoldemCard card) {
        return switch (card.rank()) {
            case ACE -> "A";
            case KING -> "K";
            case QUEEN -> "Q";
            case JACK -> "J";
            default -> Integer.toString(card.rank().ordinal() + 2);
        };
    }

    static Component category(BestFive hand) {
        return text("best." + hand.category().name().toLowerCase(Locale.ROOT));
    }

    Component handType(int seat) { return type(hands.get(seat)); }

    static Component type(BestFive hand) {
        var name = category(hand);
        String top = point(hand.cards().get(0));
        return switch (hand.category()) {
            case STRAIGHT, STRAIGHT_FLUSH, FLUSH -> t("high", name, top);
            case TWO_PAIR -> t("two_pair", top, point(hand.cards().get(2)));
            case FULL_HOUSE -> t("full_house", top, point(hand.cards().get(3)));
            default -> t("type", name, top);
        };
    }

    Component outcome(HoldemView.Seat seat) {
        if (seat.folded()) return text("fold");
        if (result.changes().get(seat.seatId()).won() == 0) return t("lost");
        if (fold()) return t("collect");
        boolean shared = false, sole = false;
        for (var pool : result.pools()) {
            var awards = pool.pot().awards();
            if (!awards.containsKey(seat.seatId())) continue;
            if (awards.size() > 1) shared = true;
            else sole = true;
        }
        return t(!shared ? "winner" : sole ? "both" : "split");
    }

    record Blinds(int small, int smallAmount, int big, int bigAmount) {}

    static Blinds next(HoldemView view) {
        var order = view.seats().stream().sorted(Comparator.comparingInt(HoldemView.Seat::chairIndex)).toList();
        int count = order.size();
        int dealer = order.indexOf(HoldemHud.seat(view, view.dealer()));
        // 下把庄位前进一席，双人时庄家兼小盲。短码最多付到本把结算余额。
        int small = (dealer + (count == 2 ? 1 : 2)) % count;
        var a = order.get(small);
        var b = order.get((small + 1) % count);
        return new Blinds(a.seatId(), Math.min(a.balance(), 10), b.seatId(), Math.min(b.balance(), 20));
    }

    Component blinds() {
        var b = next(view);
        return t("blinds", who(b.small()), b.smallAmount(), who(b.big()), b.bigAmount());
    }
}
