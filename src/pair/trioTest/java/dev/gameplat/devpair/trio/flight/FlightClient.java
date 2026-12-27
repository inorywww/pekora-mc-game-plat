package dev.gameplat.devpair.trio.flight;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.hand.LocalThrow;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltyAccepted;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 每端独立从已渲染的公共动作核对顺序、起点和落点。局外的 C 无个人快照。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class FlightClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static FlightClient current;
    private final UUID round;
    private final BlockPos center;
    private final FlightCase example;
    private final String role;
    private final FlightInput input;
    private final int source;
    private final List<Played> expected;
    private final Set<String> shots = new HashSet<>();
    private final Set<Integer> shown = new HashSet<>();
    private final long start = Util.getMillis();
    private long landed;
    private int maxFlights;
    private boolean action, origins, reveal, handedOff;
    private float yaw;

    private FlightClient(BlockPos center, ColorCardsTabletop table, FlightCase example, String role) {
        round = table.roundId();
        this.center = center;
        this.example = example;
        this.role = role;
        input = role.equals("a") && example != FlightCase.OPENING ? new FlightInput(example) : null;
        source = table.hands().stream().filter(h -> h.chairIndex() == 3).findFirst().orElseThrow().seat();
        expected = example.expected(source);
    }

    public static void begin(BlockPos center, ColorCardsTabletop table, FlightCase example, String role) {
        current = new FlightClient(center, table, example, role);
        if (current.turnedAway()) {
            // 只在点对子前转身一次，随后不再设置视角，避免测试自身掩盖镜头被拉回。
            var player = Minecraft.getInstance().player;
            var eye = player.getEyePosition();
            var away = eye.subtract(Vec3.atCenterOf(center)).multiply(1, 0, 1).yRot(.65f);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, eye.add(away));
            current.yaw = player.getYRot();
        }
    }

    private boolean turnedAway() {
        return input != null && example == FlightCase.PAIR;
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        if (current == null || current.input == null || !(event.getScreen() instanceof ColorCardsScreen screen)) return;
        var mc = Minecraft.getInstance();
        if (!mc.isWindowActive() || mc.getOverlay() != null) return;
        ClientColorCards.current().filter(v -> current.round.equals(v.roundId()))
                .ifPresent(v -> current.input.render(event, screen, v));
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        if (current == null || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var dim = mc.level.dimension().location();
        if (ClientTabletops.at(dim, current.center).filter(t -> t.roundId().equals(current.round)).isPresent()) {
            ClientTabletops.sceneAt(dim, current.center).ifPresent(scene -> current.observe(mc, scene));
        }
    }

    private void observe(Minecraft mc, TabletopScene scene) {
        int moving = scene.flights().size();
        maxFlights = Math.max(maxFlights, moving);
        if (expected.isEmpty() && scene.flights().stream().anyMatch(f -> f.face().isPresent())) {
            throw new IllegalStateException("Revealed private face in " + example);
        }
        if (example == FlightCase.OPENING) {
            if (moving > 1 && scene.hands().stream().anyMatch(h -> h.count() > 0)) grab(mc, "DEAL");
            if (scene.openingProgress().orElse(0f) > .35f) {
                reveal = true;
                grab(mc, "REVEAL");
            }
            return;
        }
        var frame = ClientTabletops.playbackAt(mc.level.dimension().location(), center).orElse(null);
        if (frame == null) return;
        var events = frame.events();
        if (example.drawCount() > 0) {
            if (example == FlightCase.PENALTY12 && events.equals(List.of(new PenaltyAccepted(source, 12)))) return;
            if (!events.equals(List.of(new Drew(source, example.drawCount())))) {
                throw new IllegalStateException("Unexpected draw " + events);
            }
            if (frame.progress() > .35f && moving > 0) grab(mc, "FLY");
        } else {
            if (!events.equals(expected) || frame.durationMillis() != TurnPacing.PLAY + (expected.size() - 1) * TurnPacing.INTERVAL) {
                throw new IllegalStateException("Unexpected order or timing " + frame);
            }
            boolean straight = example == FlightCase.REVERSE5 || example == FlightCase.THREE;
            for (var card : scene.flights()) {
                if (card.total() != expected.size() || card.straight() != straight
                        || !card.face().orElseThrow().equals(expected.get(card.index()))) {
                    throw new IllegalStateException("Wrong face or flight type " + card);
                }
                shown.add(card.index());
            }
            if (ClientColorCards.playLaunch().usingOrigins()) {
                origins = true;
                verifyHandoff(mc, scene);
            }
            if (expected.size() >= 4) {
                if (frame.elapsedMillis() >= 70 && moving > 0) grab(mc, "LIFT");
                if (frame.progress() >= .42f && moving >= 2) grab(mc, "FLY");
                if (frame.durationMillis() - frame.elapsedMillis() <= 75) grab(mc, "IMPACT");
            }
        }
        action = true;
    }

    private void verifyHandoff(Minecraft mc, TabletopScene scene) {
        // 先确认正式渲染已认领本次起点，再只读检查实际交接的帧，不能用探针代替正式渲染。
        var local = LocalThrow.sample(center, Util.getMillis());
        if (local == null || local.frame() == null) return;
        if (local.outside() != turnedAway() || local.handoff() != (turnedAway() ? .5f : CardMotion.HAND_OFF)) {
            throw new IllegalStateException("Wrong camera projection " + example);
        }
        for (var card : scene.flights()) {
            if (card.progress() < local.handoff() || local.progress(card.index()) < local.handoff()) continue;
            if ((local.origin(card) == null) != turnedAway() || local.inOverlay(card)) {
                throw new IllegalStateException("Wrong screen-to-world handoff " + example);
            }
            if (!handedOff) grab(mc, turnedAway() ? "AWAY" : "HANDOFF");
            handedOff = true;
        }
    }

    public static boolean tick(Minecraft mc, ColorCardsTabletop table, ColorCardsSnapshot view, boolean ready) {
        var test = current;
        if (Util.getMillis() - test.start > 15000) throw new IllegalStateException("Flight timeout " + test.example);
        if (!ready) return false;
        if (test.input != null) test.input.tick(mc, view, () -> {
            if (test.expected.size() >= 4 || test.example == FlightCase.PENALTY12) test.grab(mc, "SELECTED");
        });
        if (!test.finished(mc, table, view)) return false;
        current = null;
        return true;
    }

    private boolean finished(Minecraft mc, ColorCardsTabletop table, ColorCardsSnapshot view) {
        if (turnedAway() && Math.abs(Mth.wrapDegrees(mc.player.getYRot() - yaw)) > 1f) {
            throw new IllegalStateException("Camera pulled back during offscreen throw");
        }
        var turn = table.turn().orElseThrow();
        if (turn.preparing() || turn.transitionMillis() > 0
                || ClientTabletops.playbackAt(mc.level.dimension().location(), center).isPresent()) return false;
        if (example == FlightCase.OPENING) {
            if (!reveal || maxFlights == 0) throw new IllegalStateException("No deal or flip");
        } else {
            if (!action || turn.seat() == source) return false;
            if (origins != (input != null && !expected.isEmpty()) || origins != handedOff || shown.size() != expected.size()
                    || maxFlights < Math.min(2, Math.max(1, expected.size()))) {
                throw new IllegalStateException("Wrong origin or flight count for " + role + " in " + example);
            }
            int count = table.hands().stream().filter(h -> h.seat() == source).findFirst().orElseThrow().count();
            if (count != example.hand().size() - expected.size() + example.drawCount()) {
                throw new IllegalStateException("Wrong public hand size");
            }
            if (input != null) {
                var hand = view.personal().orElseThrow().hand();
                if (hand.size() != count || example == FlightCase.DRAW && hand.stream()
                        .noneMatch(card -> card.id().equals(FlightCase.NEW_CARD))) throw new IllegalStateException("Wrong hand");
            }
            if (!expected.isEmpty()) {
                var last = expected.get(expected.size() - 1);
                if (last.number() != table.piles().number() || last.color() != table.piles().faceColor()) {
                    throw new IllegalStateException("Wrong top card");
                }
            }
        }
        if (landed == 0) landed = Util.getMillis();
        if (Util.getMillis() - landed < 150) return false;
        if (expected.size() >= 4 || expected.isEmpty()) grab(mc, "LAND");
        LOG.info("[GF3] {} {} round={} origins={} handoff={} outside={} maxFlights={} order={} frames={}",
                role, example, round, origins, handedOff, turnedAway(), maxFlights, expected, shots);
        return true;
    }

    private void grab(Minecraft mc, String label) {
        if (!shots.add(label)) return;
        String name = "GF3_" + example + "_" + label + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOG.info("[GF3] FRAME {} {}", role, name));
    }
}
