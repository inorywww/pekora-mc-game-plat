package dev.gameplat.forge.compat.maid;

import com.github.tartaricacid.touhoulittlemaid.api.ILittleMaid;
import com.github.tartaricacid.touhoulittlemaid.api.LittleMaidExtension;
import com.github.tartaricacid.touhoulittlemaid.api.task.IMaidTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager;
import com.mojang.datafixers.util.Pair;
import dev.gameplat.common.world.maid.MaidWork;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.registry.SeatRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import javax.annotation.Nullable;

/** 仅由女仆模组的扩展扫描加载。工作切换沿用该模组服务端的主人身份校验。 */
@LittleMaidExtension
public final class TabletopExtension implements ILittleMaid {
    private static final ResourceLocation TASK = ResourceLocation.tryBuild(GamePlat.MOD_ID, "tabletop");

    @Override
    public void addMaidTask(TaskManager manager) {
        manager.add(new TabletopTask());
        MaidWork.install(mob -> mob instanceof EntityMaid maid && maid.getOwnerUUID() != null
                        && TASK.equals(maid.getTask().getUid()),
                level -> SeatRegistry.MAID_SEAT.get().create(level));
        MinecraftForge.EVENT_BUS.addListener(this::onLivingTick);
    }

    private void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof EntityMaid maid && maid.level() instanceof ServerLevel level
                && maid.isAlive() && maid.isRideable() && !maid.isNoAi() && maid.canBrainMoving() && MaidWork.active(maid)) {
            MaidWork.seek(level, maid);
        }
    }

    private static final class TabletopTask implements IMaidTask {
        @Override public ResourceLocation getUid() { return TASK; }

        @Override public ItemStack getIcon() {
            var table = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, "color_cards_table"));
            return table == null ? ItemStack.EMPTY : table.getDefaultInstance();
        }

        @Override public boolean isEnable(EntityMaid maid) { return maid.getOwnerUUID() != null; }
        @Override public boolean enableLookAndRandomWalk(EntityMaid maid) { return false; }
        @Override @Nullable public SoundEvent getAmbientSound(EntityMaid maid) { return null; }

        @Override
        public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createBrainTasks(EntityMaid maid) {
            // 车万女仆切换工作时重新构建行为列表，离开陪玩工作后自然恢复原有跟随。
            if (maid.level() instanceof ServerLevel) TabletopFollow.install(maid.getBrain());
            return List.of();
        }
    }
}
