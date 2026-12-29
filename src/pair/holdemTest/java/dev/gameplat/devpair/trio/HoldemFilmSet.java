package dev.gameplat.devpair.trio;

import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 仅在已校验的全新联调世界还原 T1 周围的凉亭。桌椅由正常物品放置。 */
final class HoldemFilmSet {
    static final boolean ENABLED = Boolean.getBoolean("pekora.holdem.film");

    private static int warmup;

    private HoldemFilmSet() {}

    static void build(ServerLevel level) {
        // 各端首启耗时不同，固定凉亭光照，避免准备期间跨到夜晚。
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(9500);
        level.setWeatherParameters(0, 24000, false, false);
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                int along = Math.min(Math.abs(x), Math.abs(z));
                var pos = CENTER.offset(x, 0, z);
                var plank = edge == 5 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS;
                level.setBlockAndUpdate(pos.below(), plank.defaultBlockState());
                if (edge != 7) continue;
                if (along == 3 || along == 7) {
                    for (int i = 0; i <= 4; i++) {
                        level.setBlockAndUpdate(pos.above(i), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                    }
                } else {
                    level.setBlockAndUpdate(pos, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    var detail = along == 2 ? Blocks.LANTERN.defaultBlockState()
                            : Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()
                                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
                    level.setBlockAndUpdate(pos.above(), detail);
                    level.setBlockAndUpdate(pos.above(4), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                }
            }
        }
    }

    static void sit(ServerPlayer a, ServerPlayer b, ServerPlayer c) {
        // 等待最后入服一端的原版提示自行结束，不裁切或覆盖真实画面。
        if (++warmup < 220) return;
        var seats = TableSeats.at(a.level(), CENTER);
        RoomViews.sit(a, seats.get(6).chair());
        RoomViews.sit(b, seats.get(5).chair());
        RoomViews.sit(c, seats.get(3).chair());
        HoldemChecks.check(RoomViews.current(a).orElseThrow().members().size() == 3, "film lineup");
        mark("seated", true);
    }
}
