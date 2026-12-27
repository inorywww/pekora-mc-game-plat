package dev.gameplat.common.client.colorcards.tabletop.weather;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** 只在本桌的座位上取样。不持有上一帧的天气，也不写入世界的雨量、时间或雷暴。 */
public record StormSky(float intensity, float gather) {
    static final StormSky CLEAR = new StormSky(0, 0);
    private static final float OVERCAST = .24f;

    public static boolean active() {
        return current().intensity() > 0;
    }

    public static StormSky current() {
        var view = ClientColorCards.current().orElse(null);
        if (view == null || view.personal().isEmpty() || view.table().filter(t -> !t.paused()).isEmpty()) return CLEAR;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var level = mc.level;
        if (level == null || player == null || player.isRemoved() || mc.getCameraEntity() != player
                || !MatchDisplay.mountedHere(mc, view)) return CLEAR;
        var dimension = level.dimension().location();
        var center = view.center();
        var latest = ClientTabletops.at(dimension, center).orElse(null);
        if (latest == null || !matches(view, latest, dimension, player.getUUID())
                || !(level.getBlockState(center).getBlock() instanceof TableBlock block)
                || !ColorCards.GAME.equals(block.game())) return CLEAR;
        long now = ClientColorCards.playLaunch().renderTime(Util.getMillis());
        return ClientTabletops.sceneAt(dimension, center, now).map(StormSky::sample).orElse(CLEAR);
    }

    static boolean matches(ColorCardsSnapshot view, ColorCardsTabletop latest, ResourceLocation dimension, UUID player) {
        if (latest.phase() != ColorCardsTabletop.Phase.PLAYING || !dimension.equals(view.dimension())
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
            float fade = 1 - ease(strike.progress());
            return new StormSky(maximum(strike.power()) * fade, fade);
        }
        var cloud = scene.lightning().orElse(null);
        if (cloud == null) return CLEAR;
        float peak = maximum(cloud.power());
        if (cloud.phase() == LightningPhase.PASSING) {
            float p = ease(cloud.progress());
            float start = cloud.summoned() ? 0 : OVERCAST;
            return new StormSky(start + (.75f * peak - start) * p, .72f * p);
        }
        var check = scene.lightningCheck().orElse(null);
        if (check == null) return cloud.hit() ? new StormSky(peak, 1) : new StormSky(OVERCAST, 0);
        if (check.progress() < LightningCheck.REVEAL) {
            float p = ease(check.progress() / LightningCheck.REVEAL);
            return new StormSky(peak * (.75f + .25f * p), .72f + .28f * p);
        }
        if (check.hit()) return new StormSky(peak, 1);
        float rest = 1 - ease(check.release());
        return new StormSky(OVERCAST + (peak - OVERCAST) * rest, rest);
    }

    private static float maximum(int power) {
        return .46f + .09f * (power - 2);
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }
}
