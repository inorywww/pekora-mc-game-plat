package dev.gameplat.common.client;

import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.network.ColorCardsUpdate.Panel;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/** 客户端主线程持有的单桌四色牌视图缓存。结算允许各自关闭，开新局自动清旧结算。 */
public final class ClientColorCards {
    private static Optional<ColorCardsSnapshot> current = Optional.empty();
    private static boolean expanded;
    @Nullable private static UUID dismissedSettlementRound;

    private ClientColorCards() {}

    public static Optional<ColorCardsSnapshot> current() {
        return current;
    }

    public static boolean expanded() {
        return expanded;
    }

    /** 主动收起对局界面但保留座位与对局快照，右键桌面可重新展开。 */
    public static void collapse() {
        expanded = false;
    }

    /** 各自关闭当前局结算界面回房间，不等待其他人，下一局开始自动覆盖。 */
    public static void dismissSettlement() {
        current.filter(s -> s.settlement().isPresent()).ifPresent(s -> dismissedSettlementRound = s.roundId());
        expanded = false;
    }

    public static boolean hasVisibleSettlement() {
        return current.filter(s -> s.settlement().isPresent())
                .filter(s -> !s.roundId().equals(dismissedSettlementRound))
                .isPresent();
    }

    public static boolean hasActiveMatch() {
        return current.filter(s -> s.table().isPresent() && s.settlement().isEmpty()).isPresent();
    }

    public static void replace(Optional<ColorCardsSnapshot> next, Panel panel) {
        if (next.isEmpty()) {
            current = Optional.empty();
            expanded = false;
            dismissedSettlementRound = null;
            return;
        }
        var snapshot = next.get();
        boolean sameTable = current.isPresent() && current.get().tableId().equals(snapshot.tableId());
        boolean sameRound = sameTable && current.get().roundId().equals(snapshot.roundId());

        // 切换到新桌或新对局时清除旧结算关闭记录，避免遮挡新局结算。
        if (!sameRound && !snapshot.roundId().equals(dismissedSettlementRound)) {
            dismissedSettlementRound = null;
        }

        if (snapshot.settlement().isPresent()) {
            expanded = !snapshot.roundId().equals(dismissedSettlementRound) && panel != Panel.CLOSE;
        } else {
            expanded = switch (panel) {
                case OPEN -> true;
                case CLOSE -> false;
                case KEEP -> sameTable && expanded;
            };
        }
        current = next;
    }
}
