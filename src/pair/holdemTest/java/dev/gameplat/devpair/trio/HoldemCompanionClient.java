package dev.gameplat.devpair.trio;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.forge.network.HoldemNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.HoldemCompanions.MIXED;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

final class HoldemCompanionClient {
    private static final String ADDRESS = "127.0.0.1:25566";
    private static boolean left;
    private static int wait, roomDelay, managedTicks, replacedTicks, fullTicks;
    private static long sent;

    static void disconnect(Minecraft mc, int seat) {
        left = true;
        mark("dropped", seat);
        mc.getConnection().getConnection().disconnect(Component.literal("Holdem"));
    }

    static boolean reconnecting(Minecraft mc) {
        if (!left || !(mc.screen instanceof DisconnectedScreen)) return false;
        if (has("managed-a")) {
            ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(ADDRESS),
                    new ServerData("T3", ADDRESS, false), false);
        }
        return true;
    }

    static void tick(Minecraft mc) {
        if (!has("seated")) return;
        if (MIXED && !HoldemUi.PLAYER && !has("started-match")) mc.player.getInventory().selected = 8;
        var board = HoldemClient.publicAt(mc.level.dimension().location(), CENTER).orElse(null);
        if (board != null) {
            check(board.self() == -1 && board.view().ownCards().isEmpty() && board.decision().isEmpty()
                    && board.drivers().maidIds().isEmpty(), "public leak");
        }
        var s = HoldemClient.current().orElse(null);
        if (s == null) {
            if (HoldemUi.PLAYER || has("started-match") || --roomDelay > 0) return;
            var room = ClientRoom.current().orElse(null);
            if (room == null || !room.center().equals(CENTER) || room.members().size() != (MIXED ? 4 : 1)) return;
            if (MIXED && (room.action() == RoomView.Action.READY || room.action() == RoomView.Action.START)) {
                RoomNetwork.sendAction(room);
            } else if (!MIXED && room.canFill()) {
                check(room.action() == RoomView.Action.FILL_ONLY, "solo ordinary start");
                RoomNetwork.sendAction(room, true);
            }
            roomDelay = 10;
            return;
        }
        var drivers = s.drivers();
        check(s.self() >= 0 && s.view().ownCards().size() == 2, "own hand");
        if (!MIXED) {
            check(drivers.computers().size() == 7 && s.view().handLimit() == 16, "seven computers");
            // 稍后再截图，避开原版入服和下马提醒，不延迟下注。
            if (!HoldemUi.PLAYER && ++fullTicks >= 240 && mc.level.getBlockEntity(CENTER) instanceof TableBlockEntity table
                    && table.computerChairs().size() == 7 && s.actor() != -1) {
                HoldemUi.image(mc, "full");
                if (drivers.computers().containsKey(s.actor()) && s.seconds() == 19) {
                    HoldemUi.image(mc, "computer-turn");
                }
                // 尽量核对翻牌后的布局。若连续提前收池，不把随机牌序当作测试失败。
                if (!s.view().board().isEmpty()) HoldemUi.image(mc, "full-board");
                if (!has("full-a")) mark("full-a", true);
            }
            if (!HoldemUi.PLAYER && s.view().result().isPresent() && s.view().score().isEmpty()) {
                long shown = s.view().result().orElseThrow().displayMillis() - s.seconds() * 1000L;
                if (shown >= 2_000) HoldemUi.image(mc, "awards");
                if (HoldemFilm.recordAwards(shown) && shown >= 5_000 && !has("awards-a")) {
                    HoldemUi.image(mc, "awards-late");
                    mark("awards-a", true);
                }
            }
        } else {
            check(drivers.maidIds().size() == drivers.maids().size(), "maid portrait identities");
            if (ROLE.equals("a")) {
                if (drivers.managed().size() == 1 && ++managedTicks >= 10 && !has("managed-a")) {
                    HoldemUi.image(mc, "managed");
                    mark("managed-a", true);
                }
                if (drivers.computers().size() == 1 && drivers.maids().size() == 1 && ++replacedTicks >= 10 && !has("replace-a")) {
                    HoldemUi.image(mc, "replace");
                    mark("replace-a", true);
                }
            } else if (!left && s.decision().isPresent()) {
                disconnect(mc, s.self());
                return;
            } else if (left && has("returned") && !has("back-b")) {
                check(s.self() == Integer.parseInt(read("dropped")) && drivers.managed().isEmpty(), "return control");
                mark("back-b", true);
            }
        }
        if (HoldemUi.PLAYER || s.decision().isEmpty() || s.token() == sent || ++wait < 18) return;
        var actions = s.decision().orElseThrow().actions();
        var action = actions.contains(CHECK) ? CHECK : actions.contains(CALL) ? CALL : FOLD;
        HoldemNetwork.send(HoldemRequest.bet(s, action, 0));
        sent = s.token();
        wait = 0;
    }
}
