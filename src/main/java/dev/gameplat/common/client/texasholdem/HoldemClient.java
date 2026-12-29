package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.ClientTableSeat;
import dev.gameplat.common.client.input.TableRecenter;
import dev.gameplat.common.client.input.DecisionFold;
import dev.gameplat.common.client.input.TablePresentation;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableSpaceBlock;
import dev.gameplat.common.world.table.layout.TableFootprint;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class HoldemClient {
    private record Location(ResourceLocation dimension, BlockPos center) {}
    private record Board(HoldemState state, HoldemFrame.Sample sample, HoldemAudio audio) {}
    static final HoldemAudio LOCAL_AUDIO = new HoldemAudio();
    private static HoldemFrame.Sample personal;
    private static HoldemHud.Exit exit;
    private static HoldemLayout lastLayout;
    private static HoldemSettlementText settlement;
    private static UUID dismissedRound;
    private static Integer inspectKey;
    private static final TableRecenter AIM = new TableRecenter();
    private static final Map<Location, Board> TABLES = new HashMap<>();
    private static final DecisionFold FOLD = new DecisionFold();
    static final HoldemSubmission SUBMISSION = new HoldemSubmission();
    private static Optional<HoldemState> current = Optional.empty();
    private static boolean managing;

    private HoldemClient() {}

    public static Optional<HoldemState> current() { return current; }

    public static void receive(HoldemUpdate update) {
        if (dismissedRound != null && update.state().filter(s -> s.roundId().equals(dismissedRound)
                && s.view().score().isPresent()).isPresent()) return;
        var before = current.orElse(null);
        var now = Util.getMillis();
        if (!SUBMISSION.receive(update, now)) return;
        exit = HoldemHud.Exit.between(before, update.state().orElse(null), personal, now, exit, lastLayout);
        if (before == null || update.state().isEmpty() || exit != null) lastLayout = null;
        current = update.state();
        if (current.isEmpty()) LOCAL_AUDIO.clear();
        settlement = null;
        personal = new HoldemFrame.Sample(update.time(), now);
        var s = current.orElse(null);
        if (s == null || s.self() < 0 || s.decision().isEmpty() && !s.canResume()) {
            FOLD.clear();
        } else {
            FOLD.sync(s.tableId(), s.roundId(), s.self(), s.decision().map(d -> d.id()).orElse(-1L));
            if (update.open()) FOLD.restore();
        }
        boolean same = before != null && s != null && before.self() == s.self()
                && before.tableId().equals(s.tableId()) && before.roundId().equals(s.roundId())
                && before.revision() == s.revision() && before.view().handNumber() == s.view().handNumber();
        if (!same || s.ready().total() > 0 || s.decision().isPresent() || s.canResume() || s.managementDialog() || s.view().score().isPresent()) {
            stopInspect();
        }
        // 在座右键的 open 只恢复本人的操作区。等待时只有主动点齿轮才保留管理指针。
        managing = s != null && s.self() >= 0 && s.canClear() && !s.canResume() && s.decision().isEmpty()
                && s.view().score().isEmpty() && (s.managementDialog() || managing && same);
    }

    public static void table(HoldemTableUpdate update) {
        var key = new Location(update.dimension(), update.center().immutable());
        var previous = TABLES.get(key);
        var audio = previous == null ? new HoldemAudio() : previous.audio();
        update.state().ifPresentOrElse(s -> TABLES.put(key, new Board(s,
                new HoldemFrame.Sample(update.time(), Util.getMillis()), audio)), () -> {
            audio.clear();
            TABLES.remove(key);
        });
    }

    public static Optional<HoldemState> publicAt(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(TABLES.get(new Location(dimension, center))).map(Board::state);
    }

    // 只缓存当前私人包的摊牌计算，换包或离桌立即释放，避免每帧重复评估八席牌力。
    static HoldemSettlementText settlement(HoldemState state) {
        if (settlement == null || settlement.state != state) settlement = new HoldemSettlementText(state);
        return settlement;
    }

    static void rememberLayout(HoldemLayout layout) {
        lastLayout = layout;
    }

    static HoldemHud.Exit exit(HoldemState state) {
        if (exit != null && exit.age(Util.getMillis()) >= 450) exit = null;
        return current.orElse(null) == state ? exit : null;
    }

    static HoldemFrame.Sample sample(HoldemState state) {
        if (current.orElse(null) == state) return personal;
        return TABLES.get(new Location(state.dimension(), state.center())).sample();
    }

    public static void unload(ResourceLocation dimension) {
        TABLES.entrySet().removeIf(entry -> {
            if (!entry.getKey().dimension().equals(dimension)) return false;
            entry.getValue().audio().clear();
            return true;
        });
        if (current.filter(s -> s.dimension().equals(dimension)).isPresent()) {
            receive(new HoldemUpdate(Optional.empty(), false));
        }
        AIM.cancel();
    }

    public static void clear() {
        dismissedRound = null;
        AIM.cancel();
        TABLES.values().forEach(board -> board.audio().clear());
        TABLES.clear();
        receive(new HoldemUpdate(Optional.empty(), false));
    }

    static Optional<HoldemState> visible(Minecraft mc) {
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return Optional.empty();
        return current.filter(s -> {
            if (s.self() < 0) return ClientTableSeat.canManageOnFoot(mc, s.dimension(), s.center());
            if (s.view().score().isPresent() && !mc.player.isPassenger()) {
                return mc.level.dimension().location().equals(s.dimension());
            }
            return ClientTableSeat.mounted(mc, s.dimension(), s.center(), TexasHoldem.GAME);
        });
    }

    /** 只在本人空手看本桌时隐藏原版遮挡，临时收起、环顾世界或拿起物品立即恢复。 */
    public static boolean lookingAtTable(Minecraft mc) {
        if (current.isEmpty() || FOLD.folded() || mc.player == null || mc.getCameraEntity() != mc.player
                || !mc.options.getCameraType().isFirstPerson() || !mc.player.getMainHandItem().isEmpty()
                || !mc.player.getOffhandItem().isEmpty() || mc.getOverlay() != null
                || mc.screen != null && !(mc.screen instanceof HoldemScreen)
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        var state = current.orElseThrow();
        if (state.self() < 0 || !ClientTableSeat.mounted(mc, state.dimension(), state.center(), TexasHoldem.GAME)) {
            return false;
        }
        var center = state.center();
        var pos = hit.getBlockPos();
        if (pos.equals(center)) return true;
        if (!(mc.level.getBlockState(pos).getBlock() instanceof TableSpaceBlock)) return false;
        var facing = mc.level.getBlockState(center).getValue(TableBlock.FACING);
        var area = TableFootprint.LONG.oriented(facing);
        return pos.getY() == center.getY() && Math.abs(pos.getX() - center.getX()) <= area.halfWidth()
                && Math.abs(pos.getZ() - center.getZ()) <= area.halfDepth();
    }

    static boolean settlementOpen(HoldemState s) {
        return s.ready().total() > 0 || s.view().score().isPresent();
    }

    // 整场回房时淡出只执行一次。关闭回执之前，同场在途的成绩不能把旧面板重新打开。
    static void dismissScore(HoldemState s) {
        if (current.orElse(null) != s || s.view().score().isEmpty()) return;
        dismissedRound = s.roundId();
        receive(new HoldemUpdate(Optional.empty(), false));
    }

    static boolean pointer(HoldemState s) {
        if (s.self() < 0) return s.canClear();
        return settlementOpen(s) || inspecting() || s.managementDialog() || managing
                || !FOLD.folded() && (s.canResume() || s.decision().isPresent());
    }

    // 查看时点齿轮后仍需操作菜单。松开查看键不退出，换手或授权变化由 receive 关闭。
    static void manageFromInspect() {
        if (!inspecting()) return;
        stopInspect();
        managing = true;
    }

    static void fold() {
        managing = false;
        FOLD.fold();
    }

    private static boolean playing(HoldemState state) {
        return state.self() >= 0 && !managing && !state.managementDialog() && state.view().score().isEmpty();
    }

    static boolean inspecting() { return inspectKey != null; }
    static void stopInspect() { inspectKey = null; }

    public static boolean startInspect(Minecraft mc, int code) {
        if (mc.screen != null || mc.getOverlay() != null || !mc.isWindowActive() || FOLD.folded()
                || visible(mc).filter(HoldemClient::playing).filter(s -> !pointer(s)).isEmpty()) return false;
        inspectKey = code;
        return true;
    }

    public static void releaseInspect(int code) {
        if (inspectKey != null && inspectKey == code) stopInspect();
    }

    private static boolean focused(Minecraft mc) {
        return (mc.screen == null || mc.screen instanceof HoldemScreen) && mc.getOverlay() == null
                && mc.isWindowActive() && visible(mc).filter(HoldemClient::playing).isPresent();
    }

    public static void checkFocus(Minecraft mc) {
        long now = Util.getMillis();
        for (var board : TABLES.values()) board.audio().tick(mc, board.state(), board.sample(), now, false);
        LOCAL_AUDIO.tick(mc, current.orElse(null), personal, now, true);
        if (inspecting() && (!focused(mc) || !CardShortcut.stillHeld(mc.getWindow().getWindow(), inspectKey))) {
            stopInspect();
        }
    }

    private static Optional<Vec3> center(HoldemState state) {
        return Optional.of(Vec3.atBottomCenterOf(state.center()).add(0, 1.005, 0));
    }

    public static boolean recenter(Minecraft mc) {
        if (!focused(mc)) return false;
        var state = current.orElseThrow();
        AIM.start(mc, state.tableId(), state.roundId(), () -> center(state));
        return true;
    }

    public static void updateAim(Minecraft mc) {
        if (!AIM.active()) return;
        if (!focused(mc)) {
            AIM.cancel();
            return;
        }
        var state = current.orElseThrow();
        AIM.update(mc, state.tableId(), state.roundId(), () -> center(state));
    }

    // 最后一次操作结束后指针立即释放，原版快捷栏等旧手牌淡出再恢复。
    public static boolean leavingDecision(Minecraft mc) {
        if (exit == null || exit.next() || exit.last() == null || !exit.last().expanded()
                || exit.old().decision().isEmpty() || exit.age(Util.getMillis()) >= HoldemHud.Exit.HAND_FADE
                || mc.getOverlay() != null || mc.screen != null && !(mc.screen instanceof HoldemScreen)) return false;
        return visible(mc).isPresent();
    }

    public static TablePresentation presentation(Minecraft mc) {
        return visible(mc).map(s -> TablePresentation.match(TexasHoldem.GAME.id(), pointer(s),
                playing(s), s.decision().isPresent())).orElse(TablePresentation.WORLD);
    }

    static boolean drawAsHud(HoldemState s, boolean screenOpen) {
        return s.self() >= 0 && (!pointer(s) || !screenOpen && settlementOpen(s));
    }

    public static void drawWaiting(Minecraft mc, GuiGraphics g, int hudHeight) {
        visible(mc).filter(s -> drawAsHud(s, mc.screen != null)).ifPresent(s ->
                HoldemHud.draw(g, mc.font, s,
                        HoldemLayout.waiting(g.guiWidth(), g.guiHeight(), hudHeight), FOLD.folded()));
    }
}
