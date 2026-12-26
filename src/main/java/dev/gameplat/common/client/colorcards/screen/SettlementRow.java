package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.Settlement;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** 仅供展示。身份和余牌取自终局记录，不根据重开的房间反查席位。 */
record SettlementRow(Settlement.Entry result, String name, boolean local, boolean maid) {
    static List<SettlementRow> from(ColorCardsSnapshot snapshot, UUID viewer) {
        // 终局数据已按椅位排列。稳定置顶赢家，不能按不连续的逻辑席号重排。
        return snapshot.settlement().orElseThrow().entries().stream()
                .sorted(Comparator.comparing((Settlement.Entry e) -> e.outcome() != Settlement.Outcome.WIN))
                .map(e -> fromEntry(snapshot, e, viewer))
                .toList();
    }

    private static SettlementRow fromEntry(ColorCardsSnapshot snapshot, Settlement.Entry result, UUID viewer) {
        UUID player = result.player();
        if (player == null) return new SettlementRow(result, "", false, false);
        for (var seat : snapshot.seats()) {
            if (seat.playerId().filter(player::equals).isPresent() && !seat.name().isBlank()) {
                return new SettlementRow(result, seat.name(), !seat.maid() && viewer.equals(player), seat.maid());
            }
        }
        return new SettlementRow(result, player.toString().substring(0, 8), viewer.equals(player), false);
    }
}
