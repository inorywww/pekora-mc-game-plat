package dev.gameplat.common.client.texasholdem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Place;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Point;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** 共用一批顶点绘制庄牌和筹码。每堆至多七层，仅最上层需要顶面。 */
final class HoldemChips {
    private static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/misc/white.png");
    private static final int SIDES = 12;
    private static final float[] X = new float[SIDES + 1], Z = new float[SIDES + 1];

    static {
        for (int i = 0; i <= SIDES; i++) {
            X[i] = (float) Math.cos(i * Math.PI / 6);
            Z[i] = (float) Math.sin(i * Math.PI / 6);
        }
    }

    private final PoseStack.Pose frame;
    private final VertexConsumer out;
    private final int light;
    private final int overlay;

    HoldemChips(PoseStack.Pose frame, MultiBufferSource buffers, int light, int overlay) {
        this.frame = frame;
        this.out = buffers.getBuffer(RenderType.entityCutout(WHITE));
        this.light = light;
        this.overlay = overlay;
    }

    void dealer(Point at, double lift) {
        cylinder(at, .002 + lift, .105, .024, 0x4e351e, 0xe5a341, false);
        cylinder(at, .026 + lift, .087, .003, 0x3f301f, 0xffedaf, false);
    }

    static int layers(int amount) {
        return amount <= 0 ? 0 : Math.min(7, 1 + amount / 50);
    }

    void pile(Point at, double lift, int amount, boolean gold) {
        int color = gold ? 0xebac38 : amount >= 500 ? 0x7663ae : amount >= 100 ? 0xd54942 : 0x3675bb;
        stack(at, lift, layers(amount), color);
    }

    static int prizeLayers(int amount, float travel) {
        // 贴近公共牌的奖池至多三层，移动时沿桌面低滑，给低俯角视线多让一层高度。
        return Math.min(travel > 0 && travel < 1 ? 2 : 3, layers(amount));
    }

    static double prizeLift(float travel) {
        return .010 * Math.sin(Math.PI * travel);
    }

    void prize(Point at, float travel, int amount) {
        stack(at, prizeLift(travel), prizeLayers(amount, travel), 0xf0ae36);
    }

    void returned(Point at, double lift, int amount) {
        stack(at, lift, layers(amount), 0x3aa58c);
    }

    void highlight(Point at) {
        cylinder(at, .002, .112, .001, 0x9e703a, 0xffda65, false);
        cylinder(at, .003, .094, .001, 0x185b48, 0x185b48, false);
    }

    void eligible(Place seat) {
        // 本池可争夺者在两张底牌内侧共用一条金线，不盖住牌面。
        stripe(seat.local(-.20, .164));
        stripe(seat.local(.20, .164));
        stripe(seat.local(.20, .195));
        stripe(seat.local(-.20, .195));
    }

    private void stripe(Point at) {
        out.vertex(frame.pose(), (float) at.x(), .005f, (float) at.z()).color(0xffffd366)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT)
                .normal(frame.normal(), 0, 1, 0).endVertex();
    }

    private void stack(Point at, double lift, int count, int color) {
        if (count == 0) return;
        cylinder(new Point(at.x() + .008, at.z() + .008), .001, .081, .001, 0x103e38, 0x103e38, false);
        double y = lift + .003;
        for (int i = 0; i < count; i++) {
            cylinder(at, y, .071, .004, 0x332137, 0, false);
            cylinder(at, y + .004, .071, .017, color, i == count - 1 ? color : 0, true);
            y += .021;
        }
        cylinder(at, y, .050, .002, 0xfff1d1, 0xfff1d1, false);
        cylinder(at, y + .002, .037, .002, color, color, false);
    }

    private void cylinder(Point at, double y, double radius, double height, int wall, int lid, boolean striped) {
        for (int i = 0; i < SIDES; i++) {
            double x1 = at.x() + X[i] * radius, z1 = at.z() + Z[i] * radius;
            double x2 = at.x() + X[i + 1] * radius, z2 = at.z() + Z[i + 1] * radius;
            boolean stripe = striped && i % 3 == 0;
            int edge = stripe ? 0xffebc1 : wall;
            vertex(x1, y, z1, edge, i);
            vertex(x1, y + height, z1, edge, i);
            vertex(x2, y + height, z2, edge, i + 1);
            vertex(x2, y, z2, edge, i + 1);
            if (lid == 0) continue;
            int top = stripe ? 0xffebc1 : lid;
            vertex(x2, y + height, z2, top, -1);
            vertex(x1, y + height, z1, top, -1);
            vertex(at.x(), y + height, at.z(), top, -1);
            vertex(at.x(), y + height, at.z(), top, -1);
        }
    }

    private void vertex(double x, double y, double z, int rgb, int side) {
        out.vertex(frame.pose(), (float) x, (float) y, (float) z).color(0xff000000 | rgb)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(light)
                .normal(frame.normal(), side < 0 ? 0 : X[side], side < 0 ? 1 : 0, side < 0 ? 0 : Z[side])
                .endVertex();
    }
}
