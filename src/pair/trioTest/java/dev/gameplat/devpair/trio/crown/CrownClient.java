package dev.gameplat.devpair.trio.crown;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.devpair.trio.flight.FlightCase;
import dev.gameplat.devpair.trio.flight.FlightInput;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.ColorCardsNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** GF7 三个客户端各自观察本地公开投影。A 操作顺子与成绩单，B 可通过正常请求出牌获胜。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class CrownClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static CrownClient current;
    private final BlockPos center;
    private final UUID round;
    private final CrownCase example;
    private final String role;
    private final int winner;
    private final FlightInput input;
    private final Set<String> shots = new HashSet<>();
    private final Set<Integer> announced = new HashSet<>();
    private final long start = Util.getMillis();
    private long decision = -1, submitAt, finished;
    private float progress = -1;
    private boolean ready, sent, finalCard, clearBack, pendingRefill, refilled, closed;

    private CrownClient(BlockPos center, ColorCardsTabletop table, CrownCase example, String role) {
        this.center = center;
        round = table.roundId();
        this.example = example;
        this.role = role;
        input = example == CrownCase.RUN && role.equals("a") ? new FlightInput(FlightCase.REVERSE5) : null;
        winner = hand(table.hands(), example.winnerChair()).seat();
        check(!ClientColorCards.hasVisibleSettlement() && hand(table.hands(), 3).count() == example.hand().size()
                && hand(table.hands(), 0).count() == example.opponent().size(), "rematch");
    }

    public static void begin(BlockPos center, ColorCardsTabletop table, CrownCase example, String role) {
        current = new CrownClient(center, table, example, role);
    }

    private static ColorCardsTabletop.Hand hand(List<ColorCardsTabletop.Hand> hands, int chair) {
        return hands.stream().filter(h -> h.chairIndex() == chair).findFirst().orElseThrow();
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        var test = current;
        if (test == null || !test.ready || test.input == null
                || !(event.getScreen() instanceof ColorCardsScreen screen)) return;
        var mc = Minecraft.getInstance();
        if (!mc.isWindowActive() || mc.getOverlay() != null) return;
        ClientColorCards.current().filter(v -> test.round.equals(v.roundId()) && v.personal().isPresent())
                .ifPresent(v -> test.input.render(event, screen, v));
    }

    private void play(Minecraft mc, ColorCardsSnapshot view) {
        if (input != null) {
            input.tick(mc, view, () -> grab(mc, "SELECTED"));
            return;
        }
        var me = view.personal().orElseThrow();
        var request = me.decision().orElse(null);
        if (request == null || request.automatic()) return;
        long now = Util.getMillis();
        if (decision != request.token().number()) {
            decision = request.token().number();
            sent = false;
            // 两人先后报单，留足时间分别核对双响。每次只发当前决策允许的真实牌。
            submitAt = now + (example.twoAnnouncements() ? 1650 : 400);
        }
        if (sent || now < submitAt) return;
        var cards = me.hand().stream().map(Card::id).toList();
        var ids = example == CrownCase.DUET && cards.size() == 3 ? cards.subList(0, 2) : cards.subList(0, 1);
        var action = ColorCardsActionRequest.play(view.tableId(), request.token(), ids);
        ColorCardsNetwork.sendAction(ClientColorCards.prepare(action).orElseThrow());
        sent = true;
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        var test = current;
        if (test == null || !test.ready || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var dim = mc.level.dimension().location();
        var table = ClientTabletops.at(dim, test.center).filter(t -> t.roundId().equals(test.round)).orElse(null);
        if (table == null) return;
        long now = Util.getMillis();
        ClientTabletops.sceneAt(dim, test.center, now).ifPresent(s -> test.observe(mc, table, s, now));
    }

    private void observe(Minecraft mc, ColorCardsTabletop table, TabletopScene scene, long now) {
        scene.announceNotice().ifPresent(notice -> {
            check(example.twoAnnouncements() && hand(scene.hands(), notice.chair()).oneCardLeft(), "false one");
            announced.add(notice.chair());
            grab(mc, notice.chair() == 3 ? "ONE_A" : "ONE_B");
            if (notice.ageMillis() >= 225) grab(mc, notice.chair() == 3 ? "FOLDED_A" : "FOLDED_B");
        });
        if (example == CrownCase.REFILL && table.phase() == ColorCardsTabletop.Phase.PLAYING
                && hand(table.hands(), 3).count() == 3) {
            int count = hand(scene.hands(), 3).count();
            if (count == 1) {
                pendingRefill = true;
                grab(mc, "PENDING");
            } else if (pendingRefill) {
                refilled = true;
                grab(mc, "REFILL");
            }
            if (role.equals("a")) {
                ClientColorCards.current().filter(v -> v.personal().isPresent() && v.personal().get().hand().size() == 3)
                        .ifPresent(v -> check(ClientColorCards.visibleHand(v, now).size() == count, "private refill"));
            }
        }
        if (table.phase() != ColorCardsTabletop.Phase.SETTLED) return;
        check(scene.lightning().isEmpty() && scene.reverseEffect().isEmpty() && scene.skipEffect().isEmpty()
                && scene.colorSpread().isEmpty(), "extra effects");
        // 反制收尾可以松开旧捆绑带，但不能传罚、接受罚摸或再来一次强化落点。
        scene.penaltyEffect().ifPresent(p -> {
            check(example == CrownCase.DEFENSE && p.phase() == TabletopScene.PenaltyPhase.RELEASE
                    && !p.showpiece() && p.actualDraw() == 0, "extra penalty");
            grab(mc, "RELEASE");
        });
        for (var card : scene.flights()) {
            if (card.kind() == CardFlight.FlightKind.CLEAR_BACK) {
                check(example == CrownCase.CLEAR && card.face().isEmpty(), "clear privacy");
                clearBack = true;
            } else {
                check(card.face().orElseThrow().seat() == winner, "wrong play");
                check(card.winning() == (card.index() + 1 == card.total()), "wrong final card");
                if (card.winning()) {
                    finalCard = true;
                    if (card.progress() > .48f) grab(mc, "LAST");
                }
            }
        }
        scene.roundEndEffect().ifPresent(end -> {
            check(end.winnerChair().orElseThrow() == example.winnerChair() && scene.announceNotice().isEmpty()
                    && scene.indicators().penalty() == 0, "crown seat or penalty");
            progress = end.progress();
            if (progress >= .09f) grab(mc, "WAVE");
            if (progress >= .18f) grab(mc, "RIBBONS");
            if (progress >= .46f) grab(mc, "FOLD");
            if (progress >= .66f) grab(mc, "BURST");
        });
    }

    public static boolean tick(Minecraft mc, ColorCardsTabletop table, ColorCardsSnapshot view, boolean ready) {
        var test = current;
        test.check(Util.getMillis() - test.start < 22000, "timeout " + test.shots);
        if (!ready) return false;
        test.ready = true;
        if (view != null && view.personal().isPresent()) test.play(mc, view);
        if (table.phase() != ColorCardsTabletop.Phase.SETTLED || !test.settled(mc, view)) return false;
        current = null;
        return true;
    }

    private boolean settled(Minecraft mc, ColorCardsSnapshot view) {
        if (view != null) {
            var result = view.settlement().orElse(null);
            if (result == null) return false;
            check(result.entries().size() == 2 && result.entries().stream().allMatch(e ->
                    e.outcome() == (e.seat() == winner ? Settlement.Outcome.WIN : Settlement.Outcome.LOSS)
                    && e.remaining() == (e.seat() == winner ? 0 : example.remaining())), "settlement");
            check(ClientColorCards.hasVisibleSettlement() != closed, "settlement visibility");
            if (!closed && role.equals("a") && example == CrownCase.WHEEL && progress >= .25f) {
                close(mc, true);
            }
        }
        if (ClientTabletops.playbackAt(mc.level.dimension().location(), center).isPresent()) return false;
        if (finished == 0) finished = Util.getMillis();
        if (Util.getMillis() - finished < 250) return false;
        if (role.equals("a") && !closed) {
            check(mc.screen instanceof ColorCardsScreen, "missing results");
            grab(mc, "SCORE");
            if (example == CrownCase.DUET) close(mc, false);
        }
        check(announced.equals(example.twoAnnouncements() ? Set.of(3, 0) : Set.of()), "announcements " + announced);
        check(example != CrownCase.REFILL || pendingRefill && refilled, "first refill");
        check(finalCard && progress >= .66f && clearBack == (example == CrownCase.CLEAR), "missing end " + shots);
        LOG.info("[GF7] {} {} round={} winner={} announced={} frames={}", role, example, round, winner, announced, shots);
        return true;
    }

    private void close(Minecraft mc, boolean escape) {
        check(mc.isWindowActive() && mc.screen instanceof ColorCardsScreen, "A must be foreground");
        var screen = (ColorCardsScreen) mc.screen;
        if (escape) {
            screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        } else {
            var button = ColorCardsUiLayout.settlementBox(screen.width, screen.height, 2).closeButton();
            int x = button.x() + button.width() / 2, y = button.y() + button.height() / 2;
            screen.mouseMoved(x, y);
            screen.mouseClicked(x, y, 0);
            screen.mouseReleased(x, y, 0);
        }
        closed = true;
        check(!ClientColorCards.hasVisibleSettlement(), "return");
        LOG.info("[GF7] {} RETURN escape={} progress={}", example, escape, progress);
    }

    private void check(boolean valid, String detail) {
        if (!valid) throw new IllegalStateException("GF7 " + role + " " + example + " " + detail);
    }

    private void grab(Minecraft mc, String label) {
        if (!shots.add(label)) return;
        var name = "GF7_" + example + "_" + label + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                msg -> LOG.info("[GF7] FRAME {} {}", role, name));
    }
}
