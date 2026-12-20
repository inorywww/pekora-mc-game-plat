package dev.gameplat.common.game.colorcards.stats;

import net.minecraft.world.level.storage.DimensionDataStorage;

import java.io.File;

public record AccountingFixture(ColorCardsAccounting accounting, ColorCardsStatsData data) {
    public static AccountingFixture open(File directory) {
        var storage = new DimensionDataStorage(directory, null);
        var path = directory.toPath();
        return new AccountingFixture(new ColorCardsAccounting(storage, path), ColorCardsStatsData.get(storage, path));
    }
}
