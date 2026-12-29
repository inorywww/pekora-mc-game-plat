package dev.gameplat.scene.holdem;

import dev.gameplat.common.client.texasholdem.showdown.CardFlight;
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
            int lane = privateCard ? (slot > 2 ? 1 : 0) : (398 + slot * 26 - x < 100 ? -1 : 0);
            return new Flight(id, CardFlight.straight(x, 90, 30, slot, privateCard, lane));
        }).toList());
    }

    static int holeX(int seatX, int i) { return seatX - 16 + 32 * i; }
    static float boardX(int i, float width) { return 320 + (i - 2) * (width + 2); }

    boolean uses(String id) {
        for (var flight : flights) if (flight.id.equals(id)) return true;
        return false;
    }

    record Flight(String id, CardFlight path) {
        boolean hole() { return path.hole(); }
        float x(float p) { return path.x(p); }
        float y(float p) { return path.y(p); }
    }
}
