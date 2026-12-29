package dev.gameplat.common.world.table.layout;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class TableLayouts {
    private static final Map<GameId, TableLayout> LAYOUTS = BuiltInGames.REGISTRY.bind(Map.of(
            ColorCards.GAME, square(ColorCards.GAME, 2, true),
            Doudizhu.GAME, square(Doudizhu.GAME, 2, false),
            TexasHoldem.GAME, longTable()));

    private TableLayouts() {}

    public static TableLayout forGame(GameDefinition game) {
        if (!BuiltInGames.REGISTRY.contains(game)) throw new IllegalArgumentException("Unknown game: " + game);
        return LAYOUTS.get(game.id());
    }

    private static TableLayout longTable() {
        // 西北角起顺时针。斜位在标注的四向基础上再顺转 45°，两端比长边多退一格。
        return new TableLayout(TableFootprint.LONG, TexasHoldem.CHAIRS, List.of(
                new TableLayout.Slot(new BlockPos(-2, 0, -2), Direction.EAST, true),
                new TableLayout.Slot(new BlockPos(0, 0, -2), Direction.SOUTH, false),
                new TableLayout.Slot(new BlockPos(2, 0, -2), Direction.SOUTH, true),
                new TableLayout.Slot(new BlockPos(3, 0, 0), Direction.WEST, false),
                new TableLayout.Slot(new BlockPos(2, 0, 2), Direction.WEST, true),
                new TableLayout.Slot(new BlockPos(0, 0, 2), Direction.NORTH, false),
                new TableLayout.Slot(new BlockPos(-2, 0, 2), Direction.NORTH, true),
                new TableLayout.Slot(new BlockPos(-3, 0, 0), Direction.EAST, false)));
    }

    private static TableLayout square(GameDefinition game, int distance, boolean corners) {
        var order = BuiltInGames.chairs(game.id());
        if (game.maxPlayers() > order.size()) throw new IllegalArgumentException("Too few chairs for " + game);
        var slots = new ArrayList<TableLayout.Slot>();
        var side = Direction.NORTH;
        do {
            var offset = BlockPos.ZERO.relative(side, distance);
            var inward = side.getOpposite();
            slots.add(new TableLayout.Slot(offset, inward, false));
            side = side.getClockWise();
            if (corners) slots.add(new TableLayout.Slot(offset.relative(side, distance), inward, true));
        } while (side != Direction.NORTH);
        return new TableLayout(TableFootprint.CARD, order, slots);
    }
}
