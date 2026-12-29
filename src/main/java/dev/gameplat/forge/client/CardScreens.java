package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.doudizhu.DoudizhuScreen;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.TablePresentation;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.network.LeaderboardRequest;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.DoudizhuNetwork;
import dev.gameplat.forge.network.HoldemNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static dev.gameplat.common.client.input.TablePresentation.*;

/** 事件、绘制和改键使用同一套优先级。只在切换时创建界面，不重建正在拖选或确认的实例。 */
final class CardScreens {
    private CardScreens() {}

    @FunctionalInterface
    private interface Hud {
        void draw(Minecraft mc, GuiGraphics graphics, int height);
    }

    @FunctionalInterface
    private interface WorldShortcut {
        boolean handle(Minecraft mc, CardShortcut shortcut, int code);
    }

    private record Binding(Class<? extends TableScreen> screen, Supplier<TableScreen> open,
                           Function<Minecraft, TablePresentation> presentation, Hud hud, WorldShortcut shortcut,
                           Consumer<LeaderboardRequest> leaderboard) {}

    private static final Map<GameId, Binding> GAMES = BuiltInGames.REGISTRY.bind(Map.of(
            ColorCards.GAME, new Binding(ColorCardsScreen.class, () -> colors(null), CardScreens::colorDisplay,
                    (mc, graphics, height) -> ClientColorCards.current().ifPresent(view ->
                            ClientColorCards.display().drawWaiting(graphics, mc.font, view, height)),
                    CardWorldInput::colorShortcut, ColorCardsNetwork::requestLeaderboard),
            Doudizhu.GAME, new Binding(DoudizhuScreen.class,
                    () -> new DoudizhuScreen(DoudizhuNetwork::send, DoudizhuNetwork::manage),
                    DoudizhuClient::presentation, DoudizhuClient::drawWaiting,
                    (mc, shortcut, code) -> switch (shortcut) {
                        case RECENTER -> DoudizhuClient.recenter(mc);
                        case INSPECT -> DoudizhuClient.startInspect(mc, code);
                        case NONE -> false;
                    }, DoudizhuNetwork::requestLeaderboard),
            TexasHoldem.GAME, new Binding(HoldemScreen.class, () -> new HoldemScreen(HoldemNetwork::send, CardHud::height),
                    HoldemClient::presentation, HoldemClient::drawWaiting, (mc, shortcut, code) -> switch (shortcut) {
                        case RECENTER -> HoldemClient.recenter(mc);
                        case INSPECT -> HoldemClient.startInspect(mc, code);
                        case NONE -> false;
                    }, HoldemNetwork::requestLeaderboard)));

    static ColorCardsScreen colors(Integer inspectKey) {
        return new ColorCardsScreen(ColorCardsNetwork::sendAction, ColorCardsNetwork::sendManage, inspectKey);
    }

    private static TablePresentation colorDisplay(Minecraft mc) {
        var view = ClientColorCards.current().orElse(null);
        if (view == null || !ClientColorCards.expanded()) return WORLD;
        var screen = mc.screen instanceof ColorCardsScreen cards ? cards : null;
        var surface = ClientColorCards.surface(mc.player.getUUID(), MatchDisplay.mountedHere(mc, view),
                screen != null && screen.managing(), screen != null && screen.inspecting());
        if (surface == CardInputMode.Surface.NONE) return WORLD;
        return match(ColorCards.GAME.id(), surface == CardInputMode.Surface.SCREEN,
                ClientColorCards.hasActiveMatch() && (screen == null || !screen.managing()), CardInputMode.hasDecision(view));
    }

    static TablePresentation current(Minecraft mc) {
        // 包括局外独立授权窗。该窗自行管理关闭，不能被房间或牌局覆盖。
        boolean otherScreen = mc.screen != null
                && !(mc.screen instanceof RoomPanelScreen)
                && GAMES.values().stream().noneMatch(game -> game.screen.isInstance(mc.screen));
        if (covered(mc.isWindowActive(), mc.getOverlay() != null, otherScreen)) return COVERED;
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return WORLD;
        boolean room = ClientRoom.expanded() && ClientRoom.current()
                .filter(view -> view.dimension().equals(mc.level.dimension().location())).isPresent();
        var matches = new ArrayList<TablePresentation>(GAMES.size());
        for (var game : GAMES.values()) matches.add(game.presentation.apply(mc));
        return choose(room, matches);
    }

    static boolean activeScreen(Minecraft mc, TablePresentation display) {
        return display.layer() == Layer.SCREEN && GAMES.get(display.game()).screen.isInstance(mc.screen);
    }

    static boolean shortcuts(Minecraft mc) {
        var display = current(mc);
        return display.acceptsShortcuts(mc.screen == null, activeScreen(mc, display));
    }

    static boolean worldShortcut(Minecraft mc, CardShortcut shortcut, int code) {
        if (shortcut == CardShortcut.NONE || mc.screen != null) return false;
        var display = current(mc);
        return display.acceptsShortcuts(true, false) && GAMES.get(display.game()).shortcut.handle(mc, shortcut, code);
    }

    static void requestLeaderboard(RoomView room) {
        var game = GAMES.get(room.game());
        if (game != null) game.leaderboard.accept(ClientLeaderboard.begin(room));
    }

    static void sync(Minecraft mc, Supplier<RoomPanelScreen> room) {
        var display = current(mc);
        switch (display.layer()) {
            case COVERED -> { }
            case WORLD, HUD -> {
                if (mc.screen != null) mc.setScreen(null);
            }
            case ROOM -> {
                if (!(mc.screen instanceof RoomPanelScreen)) mc.setScreen(room.get());
            }
            case SCREEN -> {
                if (!activeScreen(mc, display)) mc.setScreen(GAMES.get(display.game()).open.get());
            }
        }
    }

    static void drawHud(Minecraft mc, GuiGraphics graphics, TablePresentation display) {
        GAMES.get(display.game()).hud.draw(mc, graphics, CardHud.height(mc));
    }
}
