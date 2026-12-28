package dev.gameplat.scene.holdem;

import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** 固定牌例只取已亮牌的赢家。平分时采用本人的实际五张，不混用两家的底牌。 */
record WinningFive(List<Flight> flights) {
    static List<String> ordered(List<String> board, List<String> hole) {
        if (board.isEmpty()) return List.of();
        return BestFive.evaluate(Stream.concat(board.stream(), hole.stream()).map(HoldemCard::fromId).toList())
                .cards().stream().map(HoldemCard::id).toList();
    }

    static WinningFive from(List<String> board, List<String> hole) {
        var cards = ordered(board, hole);
        return new WinningFive(IntStream.range(0, cards.size()).mapToObj(slot -> {
            String id = cards.get(slot);
            int index = board.indexOf(id);
            boolean privateCard = index < 0;
            int x = privateCard ? holeX(170, hole.indexOf(id)) : Math.round(boardX(index, 30));
            return new Flight(id, privateCard, x, 450 + (slot - 2) * 26);
        }).toList());
    }

    static int holeX(int seatX, int i) { return seatX - 16 + 32 * i; }
    static float boardX(int i, float width) { return 320 + (i - 2) * (width + 2); }

    boolean uses(String id) {
        for (var flight : flights) if (flight.id.equals(id)) return true;
        return false;
    }

    record Flight(String id, boolean hole, int from, int to) {
        // 10 从最左移到最右，河牌 J 则要越过 9 和 7。让换序的牌从下方绕行。
        private boolean crossing() { return hole ? to > 450 : to - from < 100; }

        float x(float p) {
            float curve = crossing() ? (hole ? 64 : -46) * 4 * p * (1 - p) : 0;
            return from + (to - from) * p + curve;
        }

        float y(float p) {
            float arc = 4 * p * (1 - p);
            return 90 - 44 * p + (crossing() ? 58 * arc * (2 - arc) : (hole ? 2 : -8) * arc);
        }
    }
}
