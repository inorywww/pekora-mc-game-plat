package dev.gameplat.common.world.seat;

import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMount;
import dev.gameplat.common.world.maid.MaidWork;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;
import java.util.UUID;
import javax.annotation.Nullable;

/** 仅提供物理乘坐位置，房间身份与对局数据不随实体保存。 */
public final class SeatEntity extends Entity implements TableMount {
    // MC 俯角向下为正。配套椅只在入座、换座时应用，桌面演出也用它作为初始视角。
    public static final float TABLE_PITCH = 5.0f;
    private static final double CHAIR_HEIGHT = 10.0 / 16;
    // 真人骑乘模型原点在椅面下方，女仆的乘坐姿势已把双腿前移，原点应贴近椅面。
    private static final double PLAYER_OFFSET = 0.65;
    private static final double MAID_OFFSET = 1.0 / 16;

    @Nullable private TableBlockEntity table;
    // 只在服务端使用。新座位随机起号，换座或确认准备操作后旧请求失效。
    private long readyRevision;
    private boolean loggingOut;
    @Nullable private BlockPos anchor;
    @Nullable private UUID anchorId;
    private boolean lostChair;

    @Override @Nullable
    public Mob maid() {
        return !isRemoved() && getFirstPassenger() instanceof Mob mob && mob.getVehicle() == this ? mob : null;
    }

    public boolean seatMaid(Mob mob, TableBlockEntity target, TableSeats.Seat seat) {
        if (mob.isPassenger() || !MaidWork.active(mob) || mob.level() != level()) return false;
        anchor = target.getBlockPos();
        anchorId = target.tableId();
        alignTo(seat.chair(), seat.yaw());
        if (level().addFreshEntity(this) && mob.startRiding(this, true) && attachMaid(target)) return true;
        dismountAndDiscard();
        return false;
    }

    private boolean attachMaid(TableBlockEntity target) {
        Mob mob = maid();
        if (mob == null || !target.tableId().equals(anchorId) || !target.acceptMaid(this)) return false;
        bind(target);
        target.track(this);
        // 只设临时坐姿，阻止跟随载具的 AI 在主人离座时把她也拉下椅子。保留主人的待命设置。
        if (mob instanceof TamableAnimal animal) {
            boolean ordered = animal.isOrderedToSit();
            animal.setInSittingPose(true);
            animal.setOrderedToSit(ordered);
        }
        mob.getNavigation().stop();
        mob.setYRot(getYRot());
        mob.setYHeadRot(getYRot());
        mob.setYBodyRot(getYRot());
        return true;
    }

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
        return table == target || table == null && target.getBlockPos().equals(anchor)
                && target.tableId().equals(anchorId);
    }

    void changeChair(ServerPlayer player, @Nullable TableBlockEntity target, BlockPos chair, float yaw) {
        advanceReadyRevision();
        if (table != target) {
            if (table != null) table.release(this, player.getUUID(), false);
            table = target;
            if (table != null) table.track(this);
        }

        // 复用乘坐实体，不触发离座或重新挂载事件。
        alignTo(chair, yaw);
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
        if (unloading && anchor != null) {
            // 跨区块时桌心可能先卸载。保留真实乘客，等同一张桌子加载再核对。
            table = null;
            return;
        }
        // 区块卸载沿用原版移除流程，拆桌才主动让玩家下座。
        if (unloading) discard();
        else dismountAndDiscard();
    }

    void chairRemoved() {
        lostChair = true;
        dismountAndDiscard();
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

    void alignTo(BlockPos chair, float yaw) {
        moveTo(chair.getX() + 0.5, chair.getY() + CHAIR_HEIGHT, chair.getZ() + 0.5,
                yaw, 0);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !isVehicle() && (anchor == null ? passenger instanceof Player
                : passenger instanceof Mob mob && MaidWork.active(mob));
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
        float pitch = table == null ? 0 : TABLE_PITCH;
        if (table != null && TexasHoldem.GAME.equals(table.game())) {
            // T1 长边中位离桌心两格，端位与斜角稍远。只用距离便可兼容四种朝向。
            pitch = chairPosition().distManhattan(table.getBlockPos()) == 2 ? 18 : 16;
        }
        player.setXRot(pitch);
        player.setYHeadRot(getYRot());
        player.setYBodyRot(getYRot());
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (anchor != null && passenger instanceof TamableAnimal animal) {
            animal.setInSittingPose(animal.isOrderedToSit());
        }
        if (table != null) {
            if (anchor != null) {
                var reason = passenger.getRemovalReason();
                // 区块卸载可能先移除载具，再移除乘客。两者都要检查。
                var vehicleReason = getRemovalReason();
                table.releaseMaid(this, passenger.getUUID(), !lostChair && (reason == null || reason.shouldDestroy())
                        && (vehicleReason == null || vehicleReason.shouldDestroy()));
            } else table.release(this, passenger.getUUID(), loggingOut);
            table = null;
        }
        loggingOut = false;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // 优先落在椅背后的地面，受阻时试两侧，避免把玩家送到桌面。
        for (Direction side : TableSeats.Bearing.fromYaw(getYRot()).approaches()) {
            var pos = blockPosition().relative(side);
            Vec3 safe = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos, true);
            if (safe != null && level().getFluidState(pos).isEmpty()) return safe;
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (hasPassenger(passenger)) {
            // 乘坐位置在两端都会计算，不能依赖仅服务端持有的桌心引用。
            double offset = passenger instanceof Player ? PLAYER_OFFSET : MAID_OFFSET;
            move.accept(passenger, getX(), getY() - offset, getZ());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (!isVehicle()) {
            discard();
            return;
        }
        if (anchor == null) return;
        var mob = maid();
        if (!MaidWork.active(mob)) {
            dismountAndDiscard();
        } else if (level().hasChunkAt(anchor) && table == null) {
            if (!(level().getBlockEntity(anchor) instanceof TableBlockEntity target) || !attachMaid(target)) {
                dismountAndDiscard();
            }
        }
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("MaidTable")) {
            anchorId = tag.getUUID("MaidTable");
            anchor = BlockPos.of(tag.getLong("MaidCenter"));
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (anchor != null && anchorId != null) {
            tag.putUUID("MaidTable", anchorId);
            tag.putLong("MaidCenter", anchor.asLong());
        }
    }
}
