package dev.gameplat.common.client.texasholdem.showdown;

import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 布局、亮牌与收牌用同一份起点。只取本次摊牌已公开的牌，按真实席位 ID 匹配。 */
public record ShowdownCards(List<Side> sides, List<Move> moves, Set<HoldemCard> lit, int winner) {
    public record Side(int seat, int x, int y, int width) {
        public boolean compact() { return width < 30; }
        public int cardX(int pass) {
            return compact() ? x - 39 + pass * (width + 2) : x - 16 + pass * 32;
        }
    }

    public record Move(HoldemCard card, CardFlight path) {}

    public static List<Side> sides(HoldemView view, int self) {
        var seats = new ArrayList<Integer>();
        if (view.showdown().containsKey(self)) seats.add(self);
        for (var seat : view.seats()) {
            int id = seat.seatId();
            if (id != self && view.showdown().containsKey(id)) seats.add(id);
        }
        var sides = new ArrayList<Side>();
        for (int i = 0; i < seats.size(); i++) {
            int count = (seats.size() + 1 - i % 2) / 2;
            int step = 84 / count;
            sides.add(new Side(seats.get(i), i % 2 == 0 ? 170 : 470,
                    90 + (i / 2 * 2 + 1 - count) * step / 2, count == 1 ? 30 : Math.min(20, (step - 3) * 2 / 3)));
        }
        return List.copyOf(sides);
    }

    public static ShowdownCards of(HoldemView view, int self, Map<Integer, BestFive> hands) {
        var sides = sides(view, self);
        if (sides.isEmpty()) return new ShowdownCards(sides, List.of(), Set.of(), -1);
        var main = view.result().orElseThrow().pools().get(0);
        var lit = new HashSet<HoldemCard>();
        // 并列分别标亮，右上角只取完整的一手。本人并列时优先本人，否则按桌面席序。
        for (int id : main.pot().awards().keySet()) {
            lit.addAll(main.winningHands().getOrDefault(id, hands.get(id)).cards());
        }
        var source = sides.stream().filter(side -> main.pot().awards().containsKey(side.seat())).findFirst().orElseThrow();
        int id = source.seat();
        var best = main.winningHands().getOrDefault(id, hands.get(id)).cards();
        var hole = view.showdown().get(id);
        var starts = new ArrayList<Integer>();
        for (var card : best) {
            int i = view.board().indexOf(card);
            starts.add(i >= 0 ? 256 + 32 * i : source.cardX(hole.indexOf(card)));
        }
        var sorted = starts.stream().sorted().toList();
        boolean longCrossing = false;
        for (int i = 0; i < starts.size(); i++) {
            if (Math.abs(i - sorted.indexOf(starts.get(i))) >= 2) longCrossing = true;
        }
        var moves = new ArrayList<Move>();
        for (int i = 0; i < best.size(); i++) {
            int x = starts.get(i);
            boolean privateCard = hole.contains(best.get(i));
            int shift = i - sorted.indexOf(x);
            // 跨过多张时从下侧绕行。短距离换位沿较浅弧线，避免不同来源的牌长时间重合。
            int y = privateCard ? source.y() : 90;
            int w = privateCard ? source.width() : 30;
            var path = CardFlight.straight(x, y, w, i, privateCard, Math.abs(shift) >= 2 ? shift : 0);
            if (!longCrossing && shift < 0) {
                path = new CardFlight(x, y, w, path.to(), privateCard, -12, 32);
            }
            moves.add(new Move(best.get(i), path));
        }
        return new ShowdownCards(sides, List.copyOf(moves), Set.copyOf(lit), id);
    }

    public boolean moves(HoldemCard card) {
        for (var move : moves) if (move.card().equals(card)) return true;
        return false;
    }
}
