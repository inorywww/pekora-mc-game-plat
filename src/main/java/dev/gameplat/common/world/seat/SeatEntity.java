package dev.gameplat.common.world.seat;

import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nullable;

/** 仅提供物理乘坐位置，房间身份与对局数据不随实体保存。 */
public final class SeatEntity extends Entity implements TableMount {
    // 入座时让牌堆落在底部操作提示上方。独立椅仍平视，后续不锁定镜头。
    private static final float TABLE_PITCH = 15.0f;
    private static final double CHAIR_HEIGHT = 10.0 / 16;
    // 玩家坐姿的模型原点在椅面下方。实际贴合程度还需第三人称试玩确认。
    private static final double SITTING_OFFSET = 0.65;

    @Nullable private TableBlockEntity table;
    // 只在服务端使用。新座位随机起号，换座或确认准备操作后旧请求失效。
    private long readyRevision;
    private boolean loggingOut;

    @Override
    @Nullable
    public ServerPlayer rider() {
        return !isRemoved() && getFirstPassenger() instanceof ServerPlayer player && player.getVehicle() == this
                ? player : null;
    }

    public long readyRevision() {
        return readyRevision;
    }

    public void advanceReadyRevision() {
        readyRevision++;
    }

    void bind(@Nullable TableBlockEntity table) {
        this.table = table;
        readyRevision = ThreadLocalRandom.current().nextLong();
    }

    @Nullable
    public TableBlockEntity table() {
        return table;
    }

    public boolean belongsTo(TableBlockEntity target) {
        return table == target;
    }

    void changeChair(ServerPlayer player, @Nullable TableBlockEntity target, BlockPos chair, Direction facing) {
        advanceReadyRevision();
        if (table != target) {
            if (table != null) table.release(this, player.getUUID(), false);
            table = target;
            if (table != null) table.track(this);
        }

        // 复用乘坐实体，不触发离座或重新挂载事件。
        alignTo(chair, facing);
        hasImpulse = true;
        positionRider(player);
        faceChair(player);
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), getYRot(), player.getXRot());
    }

    @Override
    public BlockPos chairPosition() {
        return blockPosition();
    }

    @Override
    public void detachFromTable(boolean unloading) {
        // 区块卸载沿用原版移除流程，拆桌才主动让玩家下座。
        if (unloading) discard();
        else dismountAndDiscard();
    }

    public void dismountAndDiscard() {
        ejectPassengers();
        discard();
    }

    /** 玩家下线时使用，让对局按离线 5 秒规则而非在线暂离处理。 */
    public void dismountForLogout() {
        loggingOut = true;
        dismountAndDiscard();
    }

    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvisible(true);
        setInvulnerable(true);
    }

    void alignTo(BlockPos chair, Direction facing) {
        moveTo(chair.getX() + 0.5, chair.getY() + CHAIR_HEIGHT, chair.getZ() + 0.5,
                facing.toYRot(), 0);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && !isVehicle();
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (table != null) table.track(this);
        // 原版在挂载后同步玩家位置和视角。只在入座瞬间转向，避免锁住环顾。
        if (!level().isClientSide && passenger instanceof Player player) {
            faceChair(player);
        }
    }

    private void faceChair(Player player) {
        player.setYRot(getYRot());
        player.setXRot(table == null ? 0 : TABLE_PITCH);
        player.setYHeadRot(getYRot());
        player.setYBodyRot(getYRot());
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (table != null) {
            table.release(this, passenger.getUUID(), loggingOut);
            table = null;
        }
        loggingOut = false;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // 优先落在椅背后的地面，受阻时试两侧，避免把玩家送到桌面。
        Direction front = getDirection();
        for (Direction side : new Direction[]{front.getOpposite(), front.getClockWise(), front.getCounterClockWise()}) {
            var pos = blockPosition().relative(side);
            Vec3 safe = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos, true);
            if (safe != null && level().getFluidState(pos).isEmpty()) return safe;
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (hasPassenger(passenger)) {
            move.accept(passenger, getX(), getY() - SITTING_OFFSET, getZ());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !isVehicle()) discard();
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
