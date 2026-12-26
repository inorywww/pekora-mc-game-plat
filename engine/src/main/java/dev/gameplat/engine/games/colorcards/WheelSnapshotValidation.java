package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;

import static dev.gameplat.engine.games.colorcards.save.SnapshotException.Reason.CORRUPTED;

/** 转盘快照只核对已经发生的动作。恢复时不能推进随机流、改变牌区或补做任何一批摸牌。 */
final class WheelSnapshotValidation {
    private WheelSnapshotValidation() {}

    static void validate(RoundState state, ColorCardsSave save) throws SnapshotException {
        var stage = state.decisions.currentTimeout().orElse(null);
        var wheel = state.wheel;
        if ((stage != null && stage.wheel()) != (wheel != null)) {
            throw new SnapshotException(CORRUPTED, "Wheel progress does not match the active transition");
        }
        if (state.zones.deck != StandardDeck.WHEEL) {
            if (wheel != null || save.wheelSeed() != 0) {
                throw new SnapshotException(CORRUPTED, "Wheel data in a shield deck");
            }
            return;
        }
        // 新版汽水当场判定和结算，任何阶段都不应存在等待护盾的命中状态。
        if (state.lightning.hit() || stage == DecisionTimeout.LIGHTNING || stage == DecisionTimeout.AUTO_LIGHTNING) {
            throw new SnapshotException(CORRUPTED, "Pending lightning response in a wheel deck");
        }
        // 即使动画已结束，顶牌仍为转盘时也不能被坏档改成指定色并误触发自动摸牌。
        boolean wheelOnTop = state.top().kind() == CardKind.WHEEL;
        if (wheelOnTop && (state.colors().current() != CardColor.NONE || state.penalty().active())) {
            throw new SnapshotException(CORRUPTED, "Wheel cannot require a color or carry a penalty");
        }
        if (wheel == null) return;
        if (!wheelOnTop || state.turns.current().skipped() || state.pending() != null
                || save.drawnChoice().isPresent() || !Wheel.validSector(wheel.sector())
                || save.seats().stream().anyMatch(s -> s.hand().isEmpty())) {
            throw new SnapshotException(CORRUPTED, "Invalid wheel transition state");
        }

        // 首批摸完才真正换席。双人反转的奖励标记也在换席时才清除。
        boolean advanced = stage == DecisionTimeout.WHEEL_PASS || stage == DecisionTimeout.WHEEL_SODA;
        int target = advanced ? state.turns.current().seat() : state.turns.nextSeat();
        if (wheel.target() != target || (advanced && (state.turns.bonus() || state.turns.current().number() < 2))) {
            throw new SnapshotException(CORRUPTED, "Inconsistent wheel target or turn");
        }
        if (stage == DecisionTimeout.WHEEL_SODA) {
            if (wheel.rolled() == null || wheel.rolled() == CardColor.NONE || !LightningPower.valid(wheel.power())) {
                throw new SnapshotException(CORRUPTED, "Missing wheel soda result");
            }
            boolean hit = wheel.rolled() == state.colors().lightning();
            int expected = hit ? 0 : Math.min(LightningPower.MAX, wheel.power() + 1);
            if (state.lightning.power() != expected) {
                throw new SnapshotException(CORRUPTED, "Wheel soda result does not match the bottle");
            }
        } else if (wheel.rolled() != CardColor.NONE || wheel.power() != state.lightning.power()
                || (advanced && wheel.power() == 0)) {
            // Lightning.restore 已核对场上有瓶时威力为 2～8，无瓶时为 0。
            throw new SnapshotException(CORRUPTED, "Invalid wheel state before the soda check");
        }
    }
}
