package dev.gameplat.forge.client.texasholdem;

import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.client.texasholdem.HoldemTableMesh.Part;
import dev.gameplat.forge.client.texasholdem.HoldemTableMesh.Point;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;
import net.minecraftforge.client.model.pipeline.QuadBakingVertexConsumer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.function.Function;

/** 随资源包烘焙到区块，不依赖开局状态或桌心实体的可见距离。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HoldemTableModel implements IUnbakedGeometry<HoldemTableModel> {
    private final Part part;

    private HoldemTableModel(Part part) {
        this.part = part;
    }

    @SubscribeEvent
    public static void register(ModelEvent.RegisterGeometryLoaders event) {
        IGeometryLoader<HoldemTableModel> loader = (json, context) ->
                new HoldemTableModel(Part.valueOf(json.get("part").getAsString().toUpperCase(Locale.ROOT)));
        event.register("holdem_table", loader);
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                           Function<Material, TextureAtlasSprite> sprites, ModelState state,
                           ItemOverrides overrides, ResourceLocation location) {
        var model = new SimpleBakedModel.Builder(false, context.useBlockLight(), true, context.getTransforms(), overrides)
                .particle(sprites.apply(context.getMaterial("particle")));
        var sprite = sprites.apply(context.getMaterial("canvas"));
        var out = new QuadBakingVertexConsumer(model::addUnculledFace);
        out.setSprite(sprite);
        out.setShade(false);
        out.setHasAmbientOcclusion(false);
        out.setTintIndex(-1);
        float u = sprite.getU(8), v = sprite.getV(8);
        new HoldemTableMesh(part, (color, a, b, c, d) -> {
            var p = transform(a, state);
            var q = transform(b, state);
            var r = transform(c, state);
            var s = transform(d, state);
            // 对角线叉积也适用于扇形首尾退化成三角形的面。
            var normal = new Vector3f(r).sub(p).cross(new Vector3f(s).sub(q)).normalize();
            out.setDirection(Direction.getNearest(normal.x, normal.y, normal.z));
            for (var pos : new Vector3f[]{p, q, r, s}) {
                out.vertex(pos.x, pos.y, pos.z).color(0xff000000 | color).uv(u, v)
                        .normal(normal.x, normal.y, normal.z).endVertex();
            }
        }).build();
        return model.build();
    }

    private Vector3f transform(Point point, ModelState state) {
        float size = part == Part.ITEM ? .5f : 1;
        float offset = part == Part.END ? 2 : 0;
        var p = new Vector3f((float) point.x() - offset, (float) point.y() - .5f, (float) point.z()).mul(size);
        return state.getRotation().getMatrix().transformPosition(p).add(.5f, .5f, .5f);
    }
}
