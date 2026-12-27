package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.devpair.trio.crown.CrownCase;
import dev.gameplat.devpair.trio.crown.CrownClient;
import dev.gameplat.devpair.trio.effects.EffectCase;
import dev.gameplat.devpair.trio.effects.EffectClient;
import dev.gameplat.devpair.trio.flight.FlightCase;
import dev.gameplat.devpair.trio.flight.FlightClient;
import dev.gameplat.devpair.trio.penalty.PenaltyCase;
import dev.gameplat.devpair.trio.penalty.PenaltyClient;
import dev.gameplat.devpair.trio.storm.StormClient;
import dev.gameplat.devpair.trio.storm.WheelCase;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.TrioCardProbe;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 三端独立观察。标记文件仅作就绪与完成屏障，格号、数量和时钟都从本端收包取得。 */
final class WheelClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> shots = new HashSet<>();
    private static UUID round;
    private static Stage prior;
    private static boolean played, seen, reloading, reloaded;
    private static int phaseStart, count;
    private static int sector;
    private static long openedAt;
    private static WheelViews.Capture capture;
    private static FlightCase flight;
    private static EffectCase effect;
    private static PenaltyCase defense;
    private static WheelCase storm;
    private static CrownCase crown;
    private static int packets;

    private WheelClient() {}

    static void tick(Minecraft mc) {
        if (has("complete")) {
            LOG.info("[W-19] EXIT {}", ROLE);
            mc.stop();
            return;
        }
        if (ROLE.equals("c") && !reloaded) {
            if (!reloading) {
                reloading = true;
                TrioCardProbe.install(delivery -> {
                    packets++;
                    ManagementClient.receive(delivery);
                });
                mc.reloadResourcePacks().thenRunAsync(() -> {
                    for (var deck : List.of(StandardDeck.CURRENT, StandardDeck.WHEEL)) {
                        for (Card card : deck.contents()) {
                            if (CardTextures.resolveFace(card).isEmpty()) throw new IllegalStateException("Missing " + card);
                        }
                    }
                    reloaded = true;
                    LOG.info("[W-19] RELOADED wheel and legacy faces");
                }, mc);
            }
            return;
        }
        var dimension = mc.level.dimension().location();
        var latest = ClientTabletops.at(dimension, CENTER).orElse(null);
        var view = ClientColorCards.current().orElse(null);
        if (ROLE.equals("c")) {
            if (packets != 0 || view != null || ClientColorCards.management().isPresent() || ClientColorCards.hasVisibleSettlement()
                    || mc.player.isPassenger()) throw new IllegalStateException("TableC received a player view");
            if (!has("lobby-done")) {
                checkRoom(mc);
                return;
            }
            if (ClientRoom.current().isPresent() || ClientRoom.expanded()) {
                if (round != null) throw new IllegalStateException("Stale room on TableC");
                return;
            }
        }
        if (!EFFECTS && !CROWN && latest != null && latest.roundId().equals(round) && !seen
                && latest.phase() == ColorCardsTabletop.Phase.SETTLED) {
            if (prior != null || latest.hands().stream().noneMatch(h -> h.chairIndex() == 0 && h.count() == 5)
                    || latest.piles().kind() != CardKind.WHEEL) throw new IllegalStateException("Bad settlement");
            done("LAST");
            return;
        }
        if (latest == null || !ROLE.equals("c") && (view == null || !view.roundId().equals(latest.roundId())
                || !view.tableId().equals(latest.tableId()))) return;
        if (!latest.roundId().equals(round)) {
            String marker = "flight-" + latest.roundId();
            flight = FLIGHT && has(marker) ? FlightCase.valueOf(read(marker)) : null;
            if (latest.turn().orElseThrow().wheel().isPresent() || !CROWN && flight == null && target(latest).count() != 5
                    || view != null && (view.table().isEmpty() || view.table().get().wheel().isPresent())) {
                throw new IllegalStateException("Missing initial snapshot");
            }
            round = latest.roundId();
            if (FEEL) FeelClient.begin(round);
            if (FLIGHT || EFFECTS || PENALTY || STORM || CROWN) FeelSounds.beginFlight(flight);
            if (CROWN) {
                crown = CrownCase.valueOf(read("crown-" + round));
                CrownClient.begin(CENTER, latest, crown, ROLE);
            }
            if (STORM) {
                storm = WheelCase.valueOf(read("storm-" + round));
                StormClient.begin(CENTER, round, storm, ROLE, WheelViews.ENABLED);
            }
            if (flight != null) FlightClient.begin(CENTER, latest, flight, ROLE);
            if (EFFECTS) {
                effect = EffectCase.valueOf(read("effect-" + round));
                EffectClient.begin(CENTER, latest, effect, ROLE);
            }
            if (PENALTY) {
                defense = PenaltyCase.valueOf(read("penalty-" + round));
                PenaltyClient.begin(CENTER, latest, defense, ROLE);
            }
            prior = null;
            played = seen = false;
            count = 5;
            sector = -1;
            openedAt = 0;
            if (WheelViews.ENABLED && ROLE.equals("b")) capture = new WheelViews.Capture(mc, round);
            else mark("ready-" + ROLE + "-" + round, true);
        }
        if (seen) return;
        if (flight != FlightCase.PAIR || !ROLE.equals("a")) {
            // 局外机位包含整桌。三档直接落雷时让 A 稍微转向目标座，B 仍从本人坐姿看牌。
            var focus = STORM && ROLE.equals("c") ? Vec3.atCenterOf(CENTER).add(0, 1.53, -.65)
                    : Vec3.atCenterOf(CENTER).add(0, .75, 0);
            if (STORM && !WheelViews.ENABLED) {
                if (ROLE.equals("a") && (storm == WheelCase.LOW || storm == WheelCase.MIDDLE || storm == WheelCase.HIGH)) {
                    focus = Vec3.atCenterOf(CENTER).add(0, 1.54, -1.05);
                } else if (ROLE.equals("b") && storm == WheelCase.CAPPED) {
                    focus = Vec3.atCenterOf(CENTER).add(-.92, 1.48, 0);
                }
            }
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, focus);
        }
        if (flight != null || EFFECTS || PENALTY || CROWN) {
            boolean ready = has("play-" + round);
            boolean done = CROWN ? CrownClient.tick(mc, latest, view, ready)
                    : PENALTY ? PenaltyClient.tick(mc, latest, view, ready)
                    : EFFECTS ? EffectClient.tick(mc, latest, view, ready) : FlightClient.tick(mc, latest, view, ready);
            if (done) {
                if (CROWN) FeelSounds.verifyCrown(crown);
                else if (PENALTY) FeelSounds.verifyPenalty(defense);
                else if (EFFECTS) FeelSounds.verifyEffect(effect);
                else FeelSounds.verifyFlight(flight);
                seen = true;
                if (ROLE.equals("c")) LOG.info("[GF1] {} public only, personal-channel packets={}", round, packets);
                mark("seen-" + ROLE + "-" + round, true);
            }
            return;
        }
        if (capture != null && !capture.ready(mc, prior == Stage.PASS || prior == Stage.SODA)) return;
        // 操作者可能先收到末牌请求的结算回执，再收到整桌终局。等世界包到齐才断言。
        if (view != null && view.settlement().isPresent()) return;
        var board = view == null ? null : view.table().orElseThrow();
        var wheel = ClientTabletops.wheelAt(dimension, CENTER, Util.getMillis()).orElse(null);
        boolean direct = STORM && !storm.wheel();
        if (wheel == null && prior == null && (!direct || latest.turn().orElseThrow().seat() != target(latest).seat())) {
            if (FEEL && FeelClient.running() && !played && has("play-" + round)) {
                played = FeelClient.tick(mc, view);
                return;
            }
            if (ROLE.equals("a") && !played && has("play-" + round)) {
                var action = view.personal().orElseThrow().decision().orElseThrow();
                var card = action.playable().stream().filter(c -> STORM ? c.id().equals(storm.card())
                        : c.kind() == CardKind.WHEEL).findFirst().orElseThrow();
                var request = ColorCardsActionRequest.play(view.tableId(), action.token(), List.of(card.id()));
                ColorCardsNetwork.sendAction(ClientColorCards.prepare(request).orElseThrow());
                played = true;
            }
            return;
        }
        if (wheel == null) {
            var turn = latest.turn().orElseThrow();
            if (turn.wheel().isPresent() || turn.transitionMillis() > 0
                    || board != null && (board.wheel().isPresent() || !board.timer().hasDecision())) return;
            var target = target(latest);
            int expectedDuration = storm == WheelCase.COMBO ? 15000 : 30000;
            if (!direct && prior != Stage.DEAL && prior != Stage.SODA || turn.seat() != target.seat()
                    || board != null && (board.timer().durationMillis() != expectedDuration || board.actingSeat() != target.seat()
                    || ROLE.equals("b") != view.personal().flatMap(p -> p.decision()).isPresent())) {
                throw new IllegalStateException("Wrong next turn");
            }
            // 汽水的最后一张可能恰在两个客户端刻之间落地，检查切回正常回合的第一帧。
            count = ClientTabletops.sceneAt(dimension, CENTER).orElseThrow().hands().stream()
                    .filter(h -> h.seat() == target.seat()).findFirst().orElseThrow().count();
            if (target.count() != count || view != null && view.seats().stream().noneMatch(s ->
                    s.seat() == target.seat() && s.name().equals("TableB") && s.remaining() == count)
                    || ROLE.equals("b") && ClientColorCards.visibleHand(view, Util.getMillis()).size() != count) {
                throw new IllegalStateException("Missing cards");
            }
            // 等上一帧完成绘制，再保存全部落地的手牌和新回合界面。
            if (openedAt == 0) openedAt = Util.getMillis();
            // 只推迟自动报告完成，保留第一次开放操作的计时和牌数核对。落雷后继续观测并行退场。
            if (Util.getMillis() - openedAt < (STORM && storm.second > 0 ? 1900 : 300)) return;
            if (STORM) StormClient.finish(view, count);
            grab(mc, "OPEN");
            done("OPEN");
            return;
        }
        if (board != null && (board.timer().hasDecision() || view.personal().flatMap(p -> p.decision()).isPresent())) {
            throw new IllegalStateException("Premature decision");
        }
        observe(mc, latest, view, wheel);
    }

    private static void checkRoom(Minecraft mc) {
        if (!has("room-ready")) return;
        if (MANAGEMENT_UI && (!mc.isWindowActive() || mc.getOverlay() != null)) return;
        if (!has("room-click")) {
            var hit = new BlockHitResult(Vec3.atCenterOf(CENTER), Direction.UP, CENTER, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            mark("room-click", true);
            return;
        }
        var room = ClientRoom.current().orElse(null);
        if (room == null) return;
        if (!ClientRoom.expanded() || room.action() != RoomView.Action.NONE || room.members().size() != 2
                || !room.tableId().toString().equals(read("table"))) throw new IllegalStateException("Bad room preview");
        var b = room.members().stream().filter(m -> m.name().equals("TableB")).findFirst().orElseThrow();
        if (!has("checked-room") && b.ready()) mark("checked-room", true);
        else if (has("checked-room") && !has("cancelled") && !b.ready()) mark("cancelled", true);
        else if (has("cancelled") && b.ready()) {
            LOG.info("[GF1] TableC saw read-only room, cancel and ready");
            mark("lobby-done", true);
        }
    }

    private static ColorCardsTabletop.Hand target(ColorCardsTabletop latest) {
        return latest.hands().stream().filter(h -> h.chairIndex() == 0).findFirst().orElseThrow();
    }

    private static void observe(Minecraft mc, ColorCardsTabletop latest, ColorCardsSnapshot view, PublicWheel wheel) {
        var target = target(latest);
        if (target.seat() != wheel.target()) throw new IllegalStateException("Wrong target");
        if (wheel.stage() != prior) {
            if (wheel.stage().ordinal() != (prior == null ? 0 : prior.ordinal() + 1)) {
                throw new IllegalStateException("Skipped " + prior + " -> " + wheel.stage());
            }
            prior = wheel.stage();
            phaseStart = count;
            if (prior == Stage.BRAKE) sector = wheel.sector();
            if (wheel.sector() != sector || prior.spinning() && target.count() != 5
                    || prior == Stage.DEAL && target.count() != 5 + Wheel.amount(sector)
                    || prior == Stage.PASS && count != target.count()) throw new IllegalStateException("Early or lost draw");
            LOG.info("[W-19] {} {} {} sector={} rolled={} before={} after={}", ROLE, round, prior,
                    sector, wheel.rolled(), count, target.count());
        }
        var dim = mc.level.dimension().location();
        long now = Util.getMillis();
        var scene = ClientTabletops.sceneAt(dim, CENTER).orElseThrow();
        if (FLIGHT && scene.recycleStack().isPresent()) grab(mc, "RECYCLE");
        int world = scene.hands().stream().filter(h -> h.seat() == wheel.target()).findFirst().orElseThrow().count();
        int visible = view == null ? world : ClientTabletops.visibleCount(view, view.seats().stream()
                .filter(s -> s.seat() == wheel.target() && s.name().equals("TableB")).findFirst().orElseThrow(), now);
        int personal = ROLE.equals("b") ? ClientColorCards.visibleHand(view, now).size() : -1;
        // 两次取样可能恰好跨过 1 ms 的落点。只比较同一时刻的画面。
        if (now == Util.getMillis() && (world != visible || personal >= 0 && visible != personal)) {
            throw new IllegalStateException("Out of sync: " + world + "/" + visible + "/" + personal);
        }
        if (visible < count || visible > target.count()) throw new IllegalStateException("Bad flight count");
        if (prior == Stage.DEAL && wheel.elapsedMillis() >= 1100) {
            if (visible != target.count() || scene.lightningCheck().isPresent()) {
                throw new IllegalStateException("Missing first batch or premature soda during result hold");
            }
            if (wheel.elapsedMillis() < 1350) grab(mc, "HOLD");
        }
        if (visible > count && count == phaseStart) {
            LOG.info("[W-19] {} {} FIRST_LANDING {} at={}ms visible={} world={} personal={}",
                    ROLE, round, prior, wheel.elapsedMillis(), visible, world, personal);
        }
        count = visible;
        int grabAt = prior == Stage.SPIN ? 800 : 250;
        if (WheelViews.ENABLED && prior == Stage.DEAL) grabAt = 200;
        if (wheel.elapsedMillis() >= grabAt) grab(mc, prior.name());
        if (visible > phaseStart && wheel.elapsedMillis() >= 680) grab(mc, prior.name() + "_LANDING");
    }

    private static void grab(Minecraft mc, String key) {
        String name = round + "_" + key + ".png";
        if (shots.add(name)) {
            if (capture != null && (key.equals("DEAL") || key.equals("SODA"))) capture.verify(mc);
            Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                    msg -> LOG.info("[W-19] FRAME {} {}", ROLE, name));
        }
    }

    private static void done(String result) {
        if (FEEL && FeelClient.running()) FeelClient.verify();
        if (FLIGHT) FeelSounds.verifyWheel(count);
        if (STORM) FeelSounds.verifyStorm(storm);
        seen = true;
        if (ROLE.equals("c")) LOG.info("[GF1] {} public only, personal-channel packets={}", round, packets);
        LOG.info("[W-19] {} {} {} target={} sector={}", ROLE, round, result, count, sector);
        mark("seen-" + ROLE + "-" + round, true);
    }
}
