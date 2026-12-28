package dev.gameplat.common.world.table.layout;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.registry.BuiltInGames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Map;

public final class TableLayouts {
    private static final Map<GameId, TableLayout> LAYOUTS = BuiltInGames.REGISTRY.bind(Map.of(
            ColorCards.GAME, square(ColorCards.GAME, 2, true),
            Doudizhu.GAME, square(Doudizhu.GAME, 2, false)));

    private TableLayouts() {}

    public static TableLayout forGame(GameDefinition game) {
        if (!BuiltInGames.REGISTRY.contains(game)) throw new IllegalArgumentException("Unknown game: " + game);
        return LAYOUTS.get(game.id());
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
