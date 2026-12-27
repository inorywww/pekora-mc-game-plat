package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import net.minecraft.network.FriendlyByteBuf;

import java.util.List;
import java.util.Optional;

/** 两路快照共用同一份公开进度。只有顶牌为转盘时附带字段，末牌获胜或效果已结束时没有进度。 */
final class WheelCodec {
    private WheelCodec() {}

    static void write(FriendlyByteBuf out, Optional<PublicWheel> progress, List<Integer> seats) {
        out.writeBoolean(progress.isPresent());
        if (progress.isEmpty()) return;
        var wheel = progress.get();
        out.writeVarLong(wheel.turnId());
        out.writeByte(seats.indexOf(wheel.source()));
        out.writeByte(seats.indexOf(wheel.target()));
        out.writeByte(wheel.stage().ordinal());
        out.writeVarInt(wheel.elapsedMillis());
        out.writeByte(wheel.power());
        // 未揭示的字段不占字节，快转期没有格号，减速期同步停靠目标，传递结束前没有判色。
        if (wheel.stage() != Stage.SPIN) out.writeByte(wheel.sector());
        if (wheel.stage() == Stage.SODA) out.writeByte(wheel.rolled().ordinal());
    }

    static Optional<PublicWheel> read(FriendlyByteBuf in, List<Integer> seats) {
        int present = in.readUnsignedByte();
        if (present == 0) return Optional.empty();
        if (present != 1) throw new IllegalArgumentException("Invalid wheel flag");
        long turn = in.readVarLong();
        int source = in.readUnsignedByte();
        int target = in.readUnsignedByte();
        int index = in.readUnsignedByte();
        if (source >= seats.size() || target >= seats.size() || index >= Stage.values().length) {
            throw new IllegalArgumentException("Invalid wheel seat or stage");
        }
        Stage stage = Stage.values()[index];
        int elapsed = in.readVarInt();
        int power = in.readUnsignedByte();
        int sector = stage == Stage.SPIN ? -1 : in.readUnsignedByte();
        CardColor rolled = CardColor.NONE;
        if (stage == Stage.SODA) {
            int color = in.readUnsignedByte();
            if (color >= CardColor.values().length) throw new IllegalArgumentException("Invalid wheel color");
            rolled = CardColor.values()[color];
        }
        return Optional.of(new PublicWheel(turn, seats.get(source), seats.get(target), stage, elapsed, sector, power, rolled));
    }

    static void validate(ColorCardsSnapshot view) {
        view.table().ifPresent(table -> table.wheel().ifPresent(wheel -> {
            if (table.top().kind() != CardKind.WHEEL || table.colors().current() != CardColor.NONE
                    || !table.timer().equals(PublicTimer.NONE) || table.remainingMillis() != 0
                    || table.penalty() != 0 || table.lightningHit() || view.settlement().isPresent()
                    || view.personal().filter(p -> p.decision().isPresent()).isPresent()) {
                throw new IllegalArgumentException("Invalid wheel in card view");
            }
            validate(wheel, view.seats().stream().map(ColorCardsSnapshot.SeatEntry::seat).toList(),
                    table.clockwise(), table.actingSeat(), table.lightningPower(), table.colors().lightning());
        }));
    }

    static void validate(ColorCardsTabletop view) {
        view.turn().ifPresent(turn -> turn.wheel().ifPresent(wheel -> {
            if (view.piles().kind() != CardKind.WHEEL || turn.preparing() || turn.penalty() != 0
                    || turn.transitionMillis() != wheel.durationMillis() || turn.bolt().filter(PublicTurn.Bolt::hit).isPresent()) {
                throw new IllegalArgumentException("Invalid wheel on tabletop");
            }
            // 命中时瓶子已回收，桌面只有刚判出的颜色。未中时仍可核对目标色和增压结果。
            validate(wheel, view.hands().stream().map(ColorCardsTabletop.Hand::seat).toList(),
                    turn.clockwise(), turn.seat(), turn.bolt().map(PublicTurn.Bolt::power).orElse(0),
                    turn.bolt().map(PublicTurn.Bolt::targetColor).orElse(wheel.rolled()));
        }));
    }

    private static void validate(PublicWheel wheel, List<Integer> seats, boolean clockwise, int acting,
                                 int power, CardColor targetColor) {
        // 两路行序均为本局的顺时针席序。逻辑席号可以不连续，空椅不在行内。
        int source = seats.indexOf(wheel.source());
        if (source < 0 || !ColorCards.GAME.supportsPlayerCount(seats.size())
                || seats.stream().distinct().count() != seats.size()
                || seats.get(Math.floorMod(source + (clockwise ? 1 : -1), seats.size())) != wheel.target()
                || acting != wheel.actingSeat()) {
            throw new IllegalArgumentException("Invalid wheel route");
        }
        int expected = wheel.power();
        if (wheel.stage() == Stage.SODA) {
            expected = targetColor == wheel.rolled() ? 0 : Math.min(LightningPower.MAX, expected + 1);
        }
        if (power != expected) throw new IllegalArgumentException("Inconsistent wheel soda power");
    }
}
