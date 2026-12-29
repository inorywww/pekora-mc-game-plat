package dev.gameplat.common.client.room;

import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;

/** 显示顺序与房主交接、行动顺序独立。空行不代表已加入的成员。 */
final class RoomRows {
    private enum Style { OCCUPIED_CLOCKWISE, HOST_COUNTERCLOCKWISE }

    private static final Map<GameId, Style> STYLES = BuiltInGames.REGISTRY.bind(Map.of(
            ColorCards.GAME, Style.OCCUPIED_CLOCKWISE,
            TexasHoldem.GAME, Style.OCCUPIED_CLOCKWISE,
            Doudizhu.GAME, Style.HOST_COUNTERCLOCKWISE));

    private final RoomView.Member[] members;
    private final int chairMask;

    static int count(RoomView room) {
        return switch (STYLES.get(room.game())) {
            case OCCUPIED_CLOCKWISE -> room.members().size();
            case HOST_COUNTERCLOCKWISE -> BuiltInGames.REGISTRY.find(room.game()).orElseThrow().maxPlayers();
        };
    }

    static int displayedCapacity(RoomView room) {
        return switch (STYLES.get(room.game())) {
            case OCCUPIED_CLOCKWISE -> Integer.bitCount(room.chairMask());
            case HOST_COUNTERCLOCKWISE -> count(room);
        };
    }

    RoomRows(RoomView room) {
        var order = BuiltInGames.chairs(room.game());
        chairMask = room.chairMask();
        members = room.members().toArray(new RoomView.Member[count(room)]);
        Comparator<RoomView.Member> byChair = switch (STYLES.get(room.game())) {
            case OCCUPIED_CLOCKWISE -> Comparator.comparingInt(m -> order.rank(m.chairIndex()));
            case HOST_COUNTERCLOCKWISE -> {
                // 无房主的女仆房间从桌子正面起排，空椅和缺椅留在末尾。
                int host = room.members().stream().filter(RoomView.Member::host)
                        .mapToInt(RoomView.Member::chairIndex).findFirst().orElse(order.at(0));
                yield Comparator.comparingInt(m -> order.clockwiseSteps(m.chairIndex(), host));
            }
        };
        Arrays.sort(members, 0, room.members().size(), byChair);
    }

    @Nullable
    RoomView.Member occupant(int row) {
        return members[row];
    }

    String emptySeatKey(int row) {
        return row < Integer.bitCount(chairMask) ? "empty" : "missing";
    }
}
