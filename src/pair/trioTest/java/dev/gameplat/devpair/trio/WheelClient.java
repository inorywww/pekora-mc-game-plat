package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import dev.gameplat.forge.network.ColorCardsNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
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
                mc.reloadResourcePacks().thenRunAsync(() -> {
                    for (var deck : List.of(StandardDeck.CURRENT, StandardDeck.WHEEL)) {
                        for (Card card : deck.contents()) {
                            if (CardTextures.resolveFace(card).isEmpty()) throw new IllegalStateException("Missing " + card);
                        }
                    }
                    reloaded = true;
                    mark("observer", true);
                    LOG.info("[W-19] RELOADED wheel and legacy faces");
                }, mc);
            }
            return;
        }
        var dimension = mc.level.dimension().location();
        var latest = ClientTabletops.at(dimension, CENTER).orElse(null);
        var view = ClientColorCards.current().orElse(null);
        if (latest != null && latest.roundId().equals(round) && !seen && latest.phase() == ColorCardsTabletop.Phase.SETTLED) {
            if (prior != null || latest.hands().stream().noneMatch(h -> h.chairIndex() == 0 && h.count() == 5)
                    || latest.piles().kind() != CardKind.WHEEL) throw new IllegalStateException("Bad settlement");
            done("LAST");
            return;
        }
        if (latest == null || view == null || !view.roundId().equals(latest.roundId())
                || !view.tableId().equals(latest.tableId())) return;
        if (ROLE.equals("c") && view.personal().isPresent()) throw new IllegalStateException("Spectator received private data");
        if (!latest.roundId().equals(round)) {
            if (view.table().isEmpty() || view.table().get().wheel().isPresent()) {
                throw new IllegalStateException("Missing initial snapshot");
            }
            round = latest.roundId();
            prior = null;
            played = seen = false;
            count = 5;
            sector = -1;
            openedAt = 0;
            if (WheelViews.ENABLED && ROLE.equals("b")) capture = new WheelViews.Capture(mc, round);
            else mark("ready-" + ROLE + "-" + round, true);
        }
        if (seen) return;
        mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(CENTER).add(0, .75, 0));
        if (capture != null && !capture.ready(mc)) return;
        // 操作者可能先收到末牌请求的结算回执，再收到整桌终局。等世界包到齐才断言。
        if (view.settlement().isPresent()) return;
        var board = view.table().orElseThrow();
        var wheel = ClientTabletops.wheelAt(dimension, CENTER, Util.getMillis()).orElse(null);
        if (wheel == null && prior == null) {
            if (ROLE.equals("a") && !played && has("play-" + round)) {
                var action = view.personal().orElseThrow().decision().orElseThrow();
                var card = action.playable().stream().filter(c -> c.kind() == CardKind.WHEEL).findFirst().orElseThrow();
                var request = ColorCardsActionRequest.play(view.tableId(), action.token(), List.of(card.id()));
                ColorCardsNetwork.sendAction(ClientColorCards.prepare(request).orElseThrow());
                played = true;
            }
            return;
        }
        if (wheel == null) {
            if (board.wheel().isPresent() || !board.timer().hasDecision()) return;
            if (prior != Stage.DEAL && prior != Stage.SODA || board.timer().durationMillis() != 30000
                    || ROLE.equals("b") != view.personal().flatMap(p -> p.decision()).isPresent()) {
                throw new IllegalStateException("Wrong next turn");
            }
            var target = view.seats().stream().filter(s -> s.seat() == board.actingSeat()).findFirst().orElseThrow();
            // 汽水的最后一张可能恰在两个客户端刻之间落地，检查切回正常回合的第一帧。
            count = ClientTabletops.visibleCount(view, target, Util.getMillis());
            if (!target.name().equals("TableB") || target.remaining() != count
                    || ROLE.equals("b") && ClientColorCards.visibleHand(view, Util.getMillis()).size() != count) {
                throw new IllegalStateException("Missing cards");
            }
            // 等上一帧完成绘制，再保存全部落地的手牌和新回合界面。
            if (openedAt == 0) openedAt = Util.getMillis();
            if (Util.getMillis() - openedAt < 300) return;
            grab(mc, "OPEN");
            done("OPEN");
            return;
        }
        if (board.timer().hasDecision() || view.personal().flatMap(p -> p.decision()).isPresent()) {
            throw new IllegalStateException("Premature decision");
        }
        observe(mc, view, wheel);
    }

    private static void observe(Minecraft mc, ColorCardsSnapshot view, PublicWheel wheel) {
        var target = view.seats().stream().filter(s -> s.seat() == wheel.target()).findFirst().orElseThrow();
        if (!target.name().equals("TableB")) throw new IllegalStateException("Wrong target");
        if (wheel.stage() != prior) {
            if (wheel.stage().ordinal() != (prior == null ? 0 : prior.ordinal() + 1)) {
                throw new IllegalStateException("Skipped " + prior + " -> " + wheel.stage());
            }
            prior = wheel.stage();
            phaseStart = count;
            if (prior == Stage.DEAL) sector = wheel.sector();
            if (wheel.sector() != sector || prior == Stage.SPIN && target.remaining() != 5
                    || prior == Stage.DEAL && target.remaining() != 5 + Wheel.amount(sector)
                    || prior == Stage.PASS && count != target.remaining()) throw new IllegalStateException("Early or lost draw");
            LOG.info("[W-19] {} {} {} sector={} rolled={} before={} after={}", ROLE, round, prior,
                    sector, wheel.rolled(), count, target.remaining());
        }
        var dim = view.dimension();
        long now = Util.getMillis();
        int visible = ClientTabletops.visibleCount(view, target, now);
        var scene = ClientTabletops.sceneAt(dim, CENTER).orElseThrow();
        int world = scene.hands().stream().filter(h -> h.seat() == wheel.target()).findFirst().orElseThrow().count();
        int personal = ROLE.equals("b") ? ClientColorCards.visibleHand(view, now).size() : -1;
        // 两次取样可能恰好跨过 1 ms 的落点。只比较同一时刻的画面。
        if (now == Util.getMillis() && (world != visible || personal >= 0 && visible != personal)) {
            throw new IllegalStateException("Out of sync: " + world + "/" + visible + "/" + personal);
        }
        if (visible < count || visible > target.remaining()) throw new IllegalStateException("Bad flight count");
        if (prior == Stage.DEAL && wheel.elapsedMillis() >= 1100) {
            if (visible != target.remaining() || scene.lightningCheck().isPresent()) {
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
            if (capture != null && key.equals("DEAL")) capture.verify(mc);
            Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                    msg -> LOG.info("[W-19] FRAME {} {}", ROLE, name));
        }
    }

    private static void done(String result) {
        seen = true;
        LOG.info("[W-19] {} {} {} target={} sector={}", ROLE, round, result, count, sector);
        mark("seen-" + ROLE + "-" + round, true);
    }
}
