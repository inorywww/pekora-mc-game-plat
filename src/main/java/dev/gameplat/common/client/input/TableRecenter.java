package dev.gameplat.common.client.input;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** 仅改变本地朝向。按经过的毫秒采样，避免帧率和联机时钟影响转动速度。 */
public final class TableRecenter {
    private static final int DURATION = 250;
    private Flight flight;
    private TableAim lastAngle;

    record Flight(UUID table, UUID round, TableAim start, long since) {
        TableAim at(TableAim end, long now) {
            float t = Mth.clamp((now - since) / (float) DURATION, 0, 1);
            float eased = t * t * (3 - 2 * t);
            return new TableAim(Mth.lerp(eased, start.yaw(), end.yaw()),
                    Mth.lerp(eased, start.pitch(), end.pitch()));
        }
    }

    public void start(Minecraft mc, UUID table, UUID round, Supplier<Optional<Vec3>> target) {
        cancel();
        if (mc.player == null || target.get().isEmpty()) return;
        flight = new Flight(table, round,
                new TableAim(mc.player.getYRot(), mc.player.getXRot()), Util.getMillis());
    }

    public void update(Minecraft mc, UUID table, UUID round, Supplier<Optional<Vec3>> target) {
        if (flight == null) return;
        // HUD 中原版直接旋转玩家，没有 Screen.mouseMoved 回调。
        if (mc.player == null || lastAngle != null && (mc.player.getYRot() != lastAngle.yaw()
                || mc.player.getXRot() != lastAngle.pitch())) {
            cancel();
            return;
        }
        if (!flight.table.equals(table) || !flight.round.equals(round)) {
            cancel();
            return;
        }
        var end = target.get()
                .flatMap(point -> flight.start.towards(mc.player.getEyePosition(), point));
        if (end.isEmpty()) {
            cancel();
            return;
        }
        long now = Util.getMillis();
        var angle = flight.at(end.get(), now);
        // 已在每帧插值，同步上一刻角度以免原版再次插值造成抖动。
        lastAngle = angle;
        mc.player.setYRot(angle.yaw());
        mc.player.yRotO = angle.yaw();
        mc.player.setXRot(angle.pitch());
        mc.player.xRotO = angle.pitch();
        if (now - flight.since >= DURATION) cancel();
    }

    public boolean active() {
        return flight != null;
    }

    public void cancel() {
        flight = null;
        lastAngle = null;
    }
}
