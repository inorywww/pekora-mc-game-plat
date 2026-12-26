package dev.gameplat.common.client.computer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.control.ComputerAppearance;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Function;

/** 只取客户端模型层和原版纹理。每个物种独用一份部件，避免影响世界生物的姿势。 */
record ComputerModel(ModelPart root, List<ResourceLocation> textures, float scale, float seatY) {
    private static final double CUSHION = 10.0 / 16;

    static ComputerModel bake(ComputerAppearance appearance, Function<ModelLayerLocation, ModelPart> bake) {
        var textures = ComputerPortrait.of(appearance).textures();
        var model = switch (appearance) {
            case VILLAGER -> new ComputerModel(bake.apply(ModelLayers.VILLAGER), textures, 0.91f, 14);
            case PIGLIN -> new ComputerModel(bake.apply(ModelLayers.PIGLIN), textures, 0.95f, 14);
            case ZOMBIE -> new ComputerModel(bake.apply(ModelLayers.ZOMBIE), textures, 0.95f, 14);
            case SKELETON -> new ComputerModel(bake.apply(ModelLayers.SKELETON), textures, 0.95f, 13);
            case CAT -> new ComputerModel(bake.apply(ModelLayers.CAT), textures, 0.91f, 24);
            case WOLF -> new ComputerModel(bake.apply(ModelLayers.WOLF), textures, 0.93f, 24);
            case CREEPER -> new ComputerModel(bake.apply(ModelLayers.CREEPER), textures, 0.92f, 21);
        };
        model.sit(appearance);
        return model;
    }

    void place(PoseStack pose, BlockPos center, TableSeats.Seat seat, long gameTime, float partialTick) {
        var chair = seat.chair();
        pose.translate(chair.getX() - center.getX() + 0.5, CUSHION, chair.getZ() - center.getZ() + 0.5);
        // 原版模型面向 -Z，Y 轴向下。先对准椅面，再把各物种坐姿的承重点移到原点。
        pose.mulPose(Axis.YP.rotationDegrees(180 - seat.facing().toYRot()));
        pose.scale(-scale, -scale, scale);
        pose.translate(0, -seatY / 16, 0);

        // 按世界时间和椅位算绝对角度。同种外观被另一张桌子复用时不会沿用前一席的动作。
        double phase = ((gameTime % 160) + partialTick + seat.index() * 39) * Math.PI / 80;
        var head = root.getChild("head");
        head.xRot = 0.17f + 0.04f * (float) Math.sin(phase * 2);
        head.yRot = 0.09f * (float) Math.sin(phase);
        if (root.hasChild("hat")) root.getChild("hat").copyFrom(head);
    }

    private void sit(ComputerAppearance appearance) {
        // 宠物收起后腿，尾巴绕到椅背前方。坐标均为模型像素。
        switch (appearance) {
            case CAT -> {
                position("body", 0, 3.4f, -0.2f, 0.35f);
                position("head", 0, 8.5f, -4.8f, 0);
                position("tail1", 0, 22, 2.8f, -1.57f).yRot = -0.96f;
                position("tail2", 6.55f, 23, -1.8f, -2.9f).yRot = 0.4f;
            }
            case WOLF -> {
                position("body", 0, 16.35f, -0.3f, 0.38f);
                position("upper_body", -1, 12, -2.9f, 0.5f);
                position("head", -1, 9, -4.5f, 0);
                position("tail", -1, 22.9f, 3.2f, -1.57f).yRot = -1.11f;
            }
            case VILLAGER -> root.getChild("body").getChild("jacket").yScale = 0.67f;
            case PIGLIN -> {
                root.getChild("cloak").visible = false;
                root.getChild("ear").visible = false;
            }
        }
        for (String side : List.of("left", "right")) {
            int sign = side.equals("left") ? 1 : -1;
            switch (appearance) {
                case CAT -> {
                    position(side + "_front_leg", sign * 1.2f, 14, -6, -0.06f);
                    position(side + "_hind_leg", sign * 1.1f, 21, 2.3f, -1.57f);
                }
                case WOLF -> {
                    position(side + "_front_leg", sign * 1.5f - 1, 16, -4, -0.1f);
                    position(side + "_hind_leg", sign * 1.5f - 1, 23, 3.25f, -1.57f);
                }
                case CREEPER -> {
                    position(side + "_front_leg", sign * 2, 18, -1.5f, -1.4f);
                    position(side + "_hind_leg", sign * 2, 18, 0, 1.4f);
                }
                default -> {
                    var leg = root.getChild(side + "_leg");
                    leg.setRotation(-1.45f, -sign * 0.24f, 0);
                    if (appearance == ComputerAppearance.VILLAGER) continue;
                    var arm = root.getChild(side + "_arm");
                    arm.xRot = -0.48f;
                    if (appearance == ComputerAppearance.PIGLIN) {
                        root.getChild(side + "_pants").copyFrom(leg);
                        root.getChild(side + "_sleeve").copyFrom(arm);
                    }
                }
            }
        }
    }

    private ModelPart position(String name, float x, float y, float z, float pitch) {
        var part = root.getChild(name);
        part.setPos(x, y, z);
        part.xRot = pitch;
        return part;
    }
}
