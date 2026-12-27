package dev.gameplat.devpair.trio.penalty;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.devpair.trio.effects.ColorChoice;
import dev.gameplat.devpair.trio.effects.EffectCase;
import dev.gameplat.devpair.trio.flight.FlightCase;
import dev.gameplat.devpair.trio.flight.FlightInput;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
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
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A 从正常界面操作。B 只在二次反弹例通过自己的合法操作与正常网络回击。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class PenaltyClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static PenaltyClient current;
    private final BlockPos center;
    private final UUID round;
    private final PenaltyCase example;
    private final String role;
    private final int source, target;
    private final FlightInput input;
    private final ColorChoice choice = new ColorChoice();
    private final PenaltyFrames frames;
    private final Set<String> shots = new HashSet<>();
    private final long start = Util.getMillis();
    private long response, landed;
    private boolean countered, automatic;

    private PenaltyClient(BlockPos center, ColorCardsTabletop table, PenaltyCase example, String role) {
        this.center = center;
        this.round = table.roundId();
        this.example = example;
        this.role = role;
        frames = new PenaltyFrames(example, this::grab);
        input = !role.equals("a") ? null : example.accept()
                ? new FlightInput(FlightCase.PENALTY12) : new FlightInput(example.card);
        source = table.hands().stream().filter(h -> h.chairIndex() == 3).findFirst().orElseThrow().seat();
        target = table.hands().stream().filter(h -> h.chairIndex() == 0).findFirst().orElseThrow().seat();
        var turn = table.turn().orElseThrow();
        check(turn.seat() == source && turn.penalty() == example.initial, "wrong fixture");
    }

    public static void begin(BlockPos center, ColorCardsTabletop table, PenaltyCase example, String role) {
        current = new PenaltyClient(center, table, example, role);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        var test = current;
        if (test == null || test.input == null || !(event.getScreen() instanceof ColorCardsScreen screen)) return;
        var mc = Minecraft.getInstance();
        if (!mc.isWindowActive() || mc.getOverlay() != null) return;
        ClientColorCards.current().filter(v -> test.round.equals(v.roundId())).ifPresent(v -> {
            if (!test.example.choice() || !test.choice.render(event, screen, v, EffectCase.DRAW_FOUR)) {
                test.input.render(event, screen, v);
            }
        });
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        var test = current;
        if (test == null || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var dim = mc.level.dimension().location();
        if (ClientTabletops.at(dim, test.center).filter(t -> t.roundId().equals(test.round)).isPresent()) {
            ClientTabletops.sceneAt(dim, test.center).ifPresent(test.frames::sample);
        }
    }

    public static boolean tick(Minecraft mc, ColorCardsTabletop table, ColorCardsSnapshot view, boolean ready) {
        var test = current;
        long now = Util.getMillis();
        test.check(now - test.start < 16000, "timeout " + test.frames.observed);
        if (!ready) return false;
        if (view != null) test.privateWindow(view, now);
        if (test.input != null) test.input.tick(mc, view, () -> test.grab("SELECTED"));
        if (!test.finished(mc, table, view, now)) return false;
        current = null;
        return true;
    }

    private void privateWindow(ColorCardsSnapshot view, long now) {
        var me = view.personal().orElseThrow();
        var board = view.table().orElseThrow();
        var decision = me.decision().orElse(null);
        if (decision == null) return;
        check(!decision.actions().contains(Action.PASS_BONUS), "bonus from defensive reverse");
        if (!decision.actions().contains(Action.ACCEPT_PENALTY)) return;
        check(board.timer().durationMillis() == 15000 && board.actingSeat() == me.seat(), "private timer");
        if (board.penalty() >= 10) {
            check(decision.playable().stream().noneMatch(card -> card.kind() == CardKind.WILD_DRAW_FOUR
                    || board.penalty() == 12 && card.kind() == CardKind.DRAW_TWO), "uncapped play");
        }
        boolean auto = example == PenaltyCase.EARLY && me.seat() == source
                || example == PenaltyCase.REFLECT_AUTO && me.seat() == target;
        check(decision.automatic() == auto, "wrong automatic response");
        if (auto) {
            var raw = ClientColorCards.progress(now).orElseThrow();
            check(raw.remainingMillis() > 10000 && raw.forViewer(view).remainingMillis() <= 3000, "automatic duration");
            automatic = true;
        }
        if (me.seat() != target) return;
        if (response == 0) response = now;
        if (example == PenaltyCase.SODA) {
            check(me.hand().size() == 9 && decision.playable().stream().anyMatch(c -> c.id().equals(PenaltyCase.RESPONSE)),
                    "new soda card unavailable");
        }
        if (example == PenaltyCase.REFLECT_TWICE && !countered && now - response >= 1750) {
            check(decision.playable().stream().anyMatch(c -> c.id().equals(PenaltyCase.RESPONSE)), "missing B reverse");
            var action = ColorCardsActionRequest.play(view.tableId(), decision.token(), List.of(PenaltyCase.RESPONSE));
            ColorCardsNetwork.sendAction(ClientColorCards.prepare(action).orElseThrow());
            countered = true;
        }
    }

    private boolean finished(Minecraft mc, ColorCardsTabletop table, ColorCardsSnapshot view, long now) {
        var turn = table.turn().orElseThrow();
        if (turn.seat() == target && example == PenaltyCase.REFLECT_AUTO && turn.penalty() == 12) {
            check(table.piles().stockSize() == PenaltyCase.STOCK, "drew before response");
            if (now - start > 2300) grab("WAIT");
        }
        if (!frames.ready() || turn.transitionMillis() > 0
                || ClientTabletops.playbackAt(mc.level.dimension().location(), center).isPresent()) return false;
        if (landed == 0) landed = now;
        if (now - landed < 260) return false;
        frames.verify();
        var scene = ClientTabletops.sceneAt(mc.level.dimension().location(), center).orElseThrow();
        if (!example.snap()) {
            check(scene.penaltyOpacity() == 1 && scene.indicators().penaltyColor() == example.color
                    && scene.indicators().penaltySeat() == turn.seat() && scene.indicators().penalty() == example.amount,
                    "wrong steady stack");
        }
        if (input != null && example.choice()) choice.verify(EffectCase.DRAW_FOUR);
        check(automatic == (role.equals("a") && example == PenaltyCase.EARLY
                || role.equals("b") && example == PenaltyCase.REFLECT_AUTO), "missing private countdown");
        check(countered == (role.equals("b") && example == PenaltyCase.REFLECT_TWICE), "wrong counter");
        boolean back = example == PenaltyCase.REFLECT_AUTO || example == PenaltyCase.REFLECT_TWICE;
        check(turn.seat() == (back ? source : target) && turn.clockwise() == (example != PenaltyCase.REFLECT_AUTO),
                "wrong next turn");
        check(turn.penalty() == (example.snap() ? 0 : example.amount)
                && table.piles().faceColor() == example.color
                && table.piles().stockSize() == PenaltyCase.STOCK - example.draw(), "wrong total or color");
        for (var hand : table.hands()) {
            int expected = hand.seat() == source ? example.accept() ? 3 + example.draw() : 2
                    : example == PenaltyCase.REFLECT_TWICE ? 4 : example.accept() ? 5 : 5 + example.draw();
            check(hand.count() == expected, "public count");
        }
        if (view != null) {
            var me = view.personal().orElseThrow();
            var board = view.table().orElseThrow();
            check(me.decision().isPresent() == (me.seat() == turn.seat())
                    && board.timer().durationMillis() == (example.snap() ? 30000 : 15000), "private turn");
            // 在接收席最终快照上检查整组合法操作，不能因缺少「接受」而跳过验证。
            if (me.seat() == target && (example == PenaltyCase.EIGHT || example == PenaltyCase.TEN)) {
                var decision = me.decision().orElseThrow();
                var playable = decision.playable().stream().map(card -> card.kind()).toList();
                check(decision.actions().contains(Action.ACCEPT_PENALTY) && !decision.automatic()
                        && playable.containsAll(List.of(CardKind.DRAW_TWO, CardKind.REVERSE, CardKind.SKIP))
                        && playable.contains(CardKind.WILD_DRAW_FOUR) == (example == PenaltyCase.EIGHT)
                        && playable.size() == (example == PenaltyCase.EIGHT ? 4 : 3), "wrong stack or defense options");
                LOG.info("[GF5] OPTIONS {} accept=true playable={}", example, playable);
            }
            check(table.hands().stream().anyMatch(h -> h.seat() == me.seat() && h.count() == me.hand().size()),
                    "private hand");
        }
        grab("LAND");
        LOG.info("[GF5] {} {} round={} actions={} penalty={} stock={} auto={} frames={}", role, example, round,
                frames.observed, turn.penalty(), table.piles().stockSize(), automatic, shots);
        return true;
    }

    private void check(boolean ok, String detail) {
        if (!ok) throw new IllegalStateException("GF5 " + role + " " + example + " " + detail);
    }

    private void grab(String label) {
        if (!shots.add(label)) return;
        String name = "GF5_" + example + "_" + label + ".png";
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOG.info("[GF5] FRAME {} {}", role, name));
    }
}
