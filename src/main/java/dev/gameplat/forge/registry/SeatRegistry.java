package dev.gameplat.forge.registry;

import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.forge.GamePlat;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class SeatRegistry {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, GamePlat.MOD_ID);

    public static final RegistryObject<EntityType<SeatEntity>> SEAT = TYPES.register("seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.01F, 0.01F).noSave().noSummon().fireImmune()
                    .build(GamePlat.MOD_ID + ":seat"));

    // 非玩家乘客随根载具保存。若复用 noSave 的玩家椅，区块卸载会连同女仆一起丢失。
    public static final RegistryObject<EntityType<SeatEntity>> MAID_SEAT = TYPES.register("maid_seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.01F, 0.01F).noSummon().fireImmune()
                    .build(GamePlat.MOD_ID + ":maid_seat"));

    private SeatRegistry() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
