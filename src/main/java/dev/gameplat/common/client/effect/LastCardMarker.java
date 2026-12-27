package dev.gameplat.common.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.BitSet;

/** 以整手落定为零点。首次订阅、归位及暂停只显示静止的桌牌。 */
public record LastCardMarker(long age) {
    public static final long STEADY = Long.MAX_VALUE;
    public static final int NOTICE_MS = 1500;
    public static final int RISE_MS = 220;
    private static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/misc/white.png");

    public boolean notifying() {
        return age >= 0 && age < NOTICE_MS;
    }

    public float alpha() {
        if (!notifying()) return 0;
        float t = Math.min(1, Math.min(age / 150f, (NOTICE_MS - age) / 200f));
        return t * t * (3 - 2 * t);
    }

    float scale() {
        if (age < NOTICE_MS) return 0;
        if (age >= NOTICE_MS + RISE_MS) return 1;
        float t = (age - NOTICE_MS) / (float) RISE_MS;
        return .6f + .4f * t + .27f * (float) Math.sin(Math.PI * t);
    }

    /** 保留实椅、本人视角及光影阴影通道检查，路过和邻桌不显示。 */
    public static BitSet visibleChairs(TableBlockEntity table, int selfChair) {
        var visible = new BitSet();
        var mc = Minecraft.getInstance();
        var level = table.getLevel();
        if (level == null || mc.player == null || mc.getCameraEntity() != mc.player || !mc.player.isAlive()
                || ShaderPack.shadowPass() || !(mc.player.getVehicle() instanceof SeatEntity mount)
                || mount.isRemoved()) return visible;
        var seats = TableSeats.at(level, table.getBlockPos());
        if (seats.stream().noneMatch(s -> s.index() == selfChair && s.chair().equals(mount.chairPosition()))) return visible;
        boolean thirdPerson = mc.gameRenderer.getMainCamera().isDetached();
        for (var seat : seats) {
            if (seat.index() != selfChair || thirdPerson) visible.set(seat.index());
        }
        return visible;
    }

    /** 沿手牌切线摆放，略向桌内收。取远离观察席的一侧，避免斜看时数字与牌背重叠。 */
    static Vec3 base(Vec3 hand, Vec3 outward, Vec3 viewer, double height) {
        var right = new Vec3(outward.z, 0, -outward.x);
        double side = right.dot(viewer) > 1e-6 ? -1 : 1;
        // 近端角座几乎沿牌面侧视，多留一条金边的空隙给立起的手牌。
        double inset = viewer.dot(outward) > .5 ? .62 : .40;
        return hand.add(right.scale(side * height)).subtract(outward.scale(height * inset)).add(0, .006, 0);
    }

    public void draw(Vec3 hand, Vec3 outward, Vec3 viewer, double height,
                     PoseStack pose, MultiBufferSource buffers) {
        float scale = scale();
        if (scale == 0) return;
        var mc = Minecraft.getInstance();
        var foot = base(hand, outward, viewer, height);
        pose.pushPose();
        try {
            pose.translate(foot.x, foot.y, foot.z);
            pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            // 锚点在底边中央，弹出时底座不悬空。保留世界深度测试。
            float pixel = (float) (-height / CARD.length * scale);
            pose.scale(pixel, pixel, 1);
            paint(pose.last(), buffers.getBuffer(RenderType.text(WHITE)));
        } finally {
            pose.popPose();
        }
    }

    // 横向合并相同像素，避免描边、数字和牌面在同一平面叠画。
    private static final String[] CARD = {
            "  ##########  ",
            " #**********# ",
            "#*++++++++++*#",
            "#*+........+*#",
            "#*....@@...:*#",
            "#*...@@@...:*#",
            "#*..@@@@...:*#",
            "#*....@@...:*#",
            "#*....@@...:*#",
            "#*....@@...:*#",
            "#*....@@...:*#",
            "#*..@@@@@@.:*#",
            "#*..@@@@@@.:*#",
            "#*::::::::::*#",
            " #**********# ",
            "  ##########  ",
            " #++++++++++# ",
            "##############"
    };

    static void paint(PoseStack.Pose pose, VertexConsumer out) {
        for (int i = 0; i < CARD.length; i++) {
            var row = CARD[i];
            for (int start = 0, end; start < row.length(); start = end) {
                char cell = row.charAt(start);
                end = start + 1;
                while (end < row.length() && row.charAt(end) == cell) end++;
                if (cell == ' ') continue;
                int color = switch (cell) {
                    case '#' -> 0xFF532714;
                    case ':' -> 0xFF991E21;
                    case '*' -> 0xFFFFDA69;
                    case '.' -> 0xFFCC3228;
                    case '@' -> 0xFFFFF9DE;
                    default -> 0xFFDA8729;
                };
                float left = start - 7, right = end - 7;
                float top = i - CARD.length, bottom = top + 1;
                point(pose, out, left, top, color);
                point(pose, out, left, bottom, color);
                point(pose, out, right, bottom, color);
                point(pose, out, right, top, color);
            }
        }
    }

    private static void point(PoseStack.Pose pose, VertexConsumer out, float x, float y, int color) {
        out.vertex(pose.pose(), x, y, 0).color(color).uv(.5f, .5f).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }
}
