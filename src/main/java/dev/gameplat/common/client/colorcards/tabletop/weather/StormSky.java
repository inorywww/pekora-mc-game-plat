package dev.gameplat.common.client.colorcards.tabletop.weather;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.lightning.StrikePulse;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.UUID;

/** 只投影本桌公开威力。持续天色与短时蓄电、命中闪光彼此独立，始终保留世界原有天气。 */
public record StormSky(float intensity, float gather, float power, float flash, float visibility) {
    static final StormSky CLEAR = new StormSky(0, 0, 0, 0, 0);
    private static final StormRecovery RECOVERY = new StormRecovery();
    private static final float[] STRENGTH = {.45f, .52f, .60f, .68f, .76f, .83f, .90f};

    public static void clear() {
        RECOVERY.clear();
        StormDome.clear();
    }

    // 天空与头顶积云只接收校验过的本桌场景。其他桌的公开桌面不能借用本桌天气。
    record Local(StormSky sky, BlockPos center, Direction facing, TabletopScene scene, UUID round, long time) {}

    @Nullable
    private static Local leave() {
        clear();
        return null;
    }

    public static boolean active() {
        return current().intensity() > 0;
    }

    public static StormSky current() {
        var local = local();
        return local == null ? CLEAR : local.sky();
    }

    public static boolean onTable(BlockPos center) {
        var local = local();
        return local != null && local.sky().intensity() > 0 && center.equals(local.center());
    }

    @Nullable
    static Local local() {
        var view = ClientColorCards.current().orElse(null);
        if (view == null || view.personal().isEmpty() || view.table().filter(t -> !t.paused()).isEmpty()) return leave();
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var level = mc.level;
        if (level == null || player == null || !player.isAlive() || mc.getCameraEntity() != player
                || !MatchDisplay.mountedHere(mc, view)) return leave();
        var dimension = level.dimension().location();
        var center = view.center();
        var latest = ClientTabletops.at(dimension, center).orElse(null);
        var state = level.getBlockState(center);
        if (latest == null || !matches(view, latest, dimension, player.getUUID())
                || !(state.getBlock() instanceof TableBlock block)
                || !ColorCards.GAME.equals(block.game())) return leave();
        long now = EffectFrame.time(Util.getMillis());
        var scene = ClientTabletops.sceneAt(dimension, center, now).orElse(null);
        if (scene == null) return leave();
        // 队列会按展示预算压缩。按已经过的实际毫秒起算，低帧率下的首次采样不会延长退场。
        long age = scene.lightningStrike().isEmpty() ? 0 : ClientTabletops.playbackAt(dimension, center, now)
                .map(PlaybackFrame::wallElapsedMillis).orElse(0L);
        var key = new Key(dimension, center.immutable(), latest.tableId(), latest.roundId());
        var sky = RECOVERY.sample(key, view.personal().orElseThrow().seat(), scene, now, age);
        return new Local(sky, center, state.getValue(TableBlock.FACING), scene, latest.roundId(), now);
    }

    static boolean matches(ColorCardsSnapshot view, ColorCardsTabletop latest, ResourceLocation dimension, UUID player) {
        // 结算私包可能先于公开桌面抵达，任一通道结束就停止天气。
        if (view.settlement().isPresent() || latest.phase() != ColorCardsTabletop.Phase.PLAYING
                || !dimension.equals(view.dimension())
                || !latest.tableId().equals(view.tableId()) || !latest.roundId().equals(view.roundId())
                || view.personal().isEmpty() || view.table().filter(t -> !t.paused()).isEmpty()) return false;
        int seat = view.personal().get().seat();
        return latest.hands().stream().anyMatch(h -> h.seat() == seat && h.operator().filter(player::equals).isPresent())
                && view.seats().stream().anyMatch(e -> e.seat() == seat && e.playerId().filter(player::equals).isPresent()
                && e.status() == ColorCardsSnapshot.SeatStatus.SEATED);
    }

    static StormSky sample(TabletopScene scene) {
        var strike = scene.lightningStrike().orElse(null);
        if (strike != null) {
            float flash = strike.outcome() == StrikeOutcome.HAND_STRIKE
                    ? (float) StrikePulse.sample(strike.power(), strike.progress()).light() : 0;
            return of(strike.power(), 1 - ease(strike.progress() * 2), flash, 1);
        }
        var cloud = scene.lightning().orElse(null);
        if (cloud == null) return CLEAR;
        if (cloud.phase() == LightningPhase.PASSING) {
            // 只有打出新闪电才从晴空卷入。换座时整片天色与风声保持上一档。
            return of(cloud.power(), 0, 0, cloud.summoned() ? ease(cloud.progress()) : 1);
        }
        var check = scene.lightningCheck().orElse(null);
        if (check == null) return of(cloud.power(), cloud.hit() ? 1 : 0, 0, 1);
        float charge = ease(check.progress() / LightningCheck.REVEAL);
        if (check.progress() >= LightningCheck.REVEAL && !check.hit()) charge = 1 - ease(check.release());
        return of(check.displayPower(), charge, 0, 1);
    }

    static StormSky of(float power, float gather, float flash, float visibility) {
        if (visibility <= 0) return CLEAR;
        float level = power - LightningStyle.MIN_POWER;
        int i = (int) level;
        float start = STRENGTH[i];
        float next = STRENGTH[Math.min(i + 1, STRENGTH.length - 1)];
        return new StormSky((start + (next - start) * (level - i)) * visibility,
                gather, power, flash, visibility);
    }

    static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
