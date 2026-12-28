package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.server.level.ServerPlayer;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;

/** T2 两场都经正式终局回房。只负责安排三台客户端的物理位置，不代替客户端下注。 */
final class HoldemUiServer {
    static final boolean UI = Boolean.getBoolean("pekora.holdem.ui");
    static final boolean MANUAL = Boolean.getBoolean("pekora.holdem.play");

    static void tick(TableBlockEntity table, ServerPlayer a, ServerPlayer b, ServerPlayer c) {
        var seats = TableSeats.at(a.level(), CENTER);
        if (!has("pair")) {
            RoomViews.sit(a, seats.get(6).chair());
            RoomViews.sit(b, seats.get(5).chair());
            check(RoomViews.current(a).orElseThrow().members().size() == 2, "two seats");
            mark("pair", true);
        } else if (!has("trio")) {
            if (!has("room2-a") || !has("room2-b") || !has("passer")) return;
            check(!table.hasActiveMatch(), "pair still active");
            RoomViews.sit(c, seats.get(3).chair());
            check(RoomViews.current(c).orElseThrow().members().size() == 3, "three seats");
            mark("trio", true);
        } else if (!has("complete") && has("room3-a") && has("room3-b") && has("room3-c")) {
            check(!table.hasActiveMatch(), "trio still active");
            LogUtils.getLogger().info("[H6] PASS heads-up+passer+trio scores and individual returns");
            mark("complete", true);
        }
    }
}
