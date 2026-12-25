package dev.gameplat.forge.registry;

import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.GameChairBlock;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableItem;
import dev.gameplat.common.world.table.TableSpaceBlock;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.forge.GamePlat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class FurnitureRegistry {
    private FurnitureRegistry() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, GamePlat.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, GamePlat.MOD_ID);

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, GamePlat.MOD_ID);

    private static final RegistryObject<TableBlock> COLOR_CARDS_TABLE = registerTable(ColorCards.GAME);
    private static final RegistryObject<TableBlock> DOUDIZHU_TABLE = registerTable(Doudizhu.GAME);
    private static final RegistryObject<GameChairBlock> GAME_CHAIR = BLOCKS.register("game_chair",
            () -> new GameChairBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion(),
                    SeatRegistry.SEAT, RoomViews::sit));
    // 占位块随桌子生成，不单独注册物品或掉落物。
    private static final RegistryObject<TableSpaceBlock> TABLE_SPACE = BLOCKS.register("table_space",
            () -> new TableSpaceBlock(tableProperties().noLootTable()));

    public static final RegistryObject<BlockEntityType<TableBlockEntity>> TABLE_ENTITY =
            BLOCK_ENTITIES.register("table", () -> BlockEntityType.Builder
                    .of(FurnitureRegistry::createTableEntity, COLOR_CARDS_TABLE.get(), DOUDIZHU_TABLE.get()).build(null));

    private static RegistryObject<TableBlock> registerTable(GameDefinition game) {
        String id = game.id().value() + "_table";
        var table = BLOCKS.register(id,
                () -> new TableBlock(tableProperties(), game, FurnitureRegistry::createTableEntity, RoomViews::inspect));
        ITEMS.register(id, () -> new TableItem(table.get(), TABLE_SPACE.get(), new Item.Properties()));
        return table;
    }

    private static TableBlockEntity createTableEntity(BlockPos pos, BlockState state) {
        return new TableBlockEntity(TABLE_ENTITY.get(), pos, state);
    }

    private static BlockBehaviour.Properties tableProperties() {
        return BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    public static void register(IEventBus bus) {
        ITEMS.register(GAME_CHAIR.getId().getPath(), () -> new BlockItem(GAME_CHAIR.get(), new Item.Properties()));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener(FurnitureRegistry::addToCreativeTab);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(COLOR_CARDS_TABLE.get());
            event.accept(DOUDIZHU_TABLE.get());
            event.accept(GAME_CHAIR.get());
        }
    }
}
