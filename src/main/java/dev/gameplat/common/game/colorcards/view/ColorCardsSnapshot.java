package dev.gameplat.common.game.colorcards.view;

import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 面向单个接收者的四色牌网络视图快照。
 * 只携带公开桌面、接收者本人的手牌/合法操作及本人可用的管理入口，绝不包含完整牌序或其他席位私牌。
 */
public record ColorCardsSnapshot(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                                 List<SeatEntry> seats, Optional<ColorCardsView.Table> table,
                                 Optional<ColorCardsView.Personal> personal, Optional<Settlement> settlement,
                                 long announceSeq, Optional<UUID> announcedPlayer, ManageCaps manage) {
    /** MANAGED 只供头像展示，归座与接替权限仍由服务端按真实在线状态判定。 */
    public enum SeatStatus { SEATED, AWAY, OFFLINE, VACANT, MANAGED }

    public record SeatEntry(int seat, Optional<UUID> playerId, String name, int remaining, SeatStatus status,
                            boolean maid) {
        public SeatEntry(int seat, Optional<UUID> playerId, String name, int remaining, SeatStatus status) {
            this(seat, playerId, name, remaining, status, false);
        }

        public SeatEntry(int seat, UUID playerId, String name, int remaining) {
            this(seat, Optional.ofNullable(playerId), name, remaining,
                    playerId == null ? SeatStatus.VACANT : SeatStatus.SEATED);
        }
    }

    public record ManageCaps(boolean canResume, boolean canYield, boolean canClear, List<Integer> takeoverSeats,
                             long revision, boolean needsMaidReplacement) {
        public ManageCaps(boolean canResume, boolean canYield, boolean canClear, List<Integer> takeoverSeats, long revision) {
            this(canResume, canYield, canClear, takeoverSeats, revision, false);
        }

        public static final ManageCaps NONE = new ManageCaps(false, false, false, List.of(), 0);

        public ManageCaps {
            takeoverSeats = List.copyOf(takeoverSeats);
        }
    }

    public ColorCardsSnapshot(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                              List<SeatEntry> seats, Optional<ColorCardsView.Table> table,
                              Optional<ColorCardsView.Personal> personal, Optional<Settlement> settlement,
                              long announceSeq, Optional<UUID> announcedPlayer) {
        this(dimension, center, tableId, roundId, seats, table, personal, settlement,
                announceSeq, announcedPlayer, ManageCaps.NONE);
    }

    public ColorCardsSnapshot {
        center = center.immutable();
        seats = List.copyOf(seats);
        manage = manage == null ? ManageCaps.NONE : manage;
    }

    /** 将毫秒剩余时间折叠为向上取整秒数，用于判断状态未变时是否跨秒需重发。 */
    public boolean sameSyncState(ColorCardsSnapshot other) {
        if (other == null) return false;
        if (!dimension.equals(other.dimension) || !center.equals(other.center)
                || !tableId.equals(other.tableId) || !roundId.equals(other.roundId)
                || !seats.equals(other.seats) || !personal.equals(other.personal)
                || !settlement.equals(other.settlement) || announceSeq != other.announceSeq
                || !announcedPlayer.equals(other.announcedPlayer) || !manage.equals(other.manage)) {
            return false;
        }
        if (table.isEmpty() != other.table.isEmpty()) return false;
        if (table.isEmpty()) return true;
        var a = table.get();
        var b = other.table.get();
        return a.top().equals(b.top()) && a.colors().equals(b.colors())
                && a.stockSize() == b.stockSize() && a.actingSeat() == b.actingSeat()
                && a.clockwise() == b.clockwise() && a.penalty() == b.penalty()
                && a.lightningPower() == b.lightningPower() && a.lightningHit() == b.lightningHit()
                && a.paused() == b.paused() && a.timer().equals(b.timer())
                && ColorCardsTabletop.sameWheel(a.wheel(), b.wheel())
                && ceilSeconds(a.remainingMillis()) == ceilSeconds(b.remainingMillis());
    }

    public static long ceilSeconds(long millis) {
        return millis <= 0 ? 0 : (millis + 999L) / 1000L;
    }
}
