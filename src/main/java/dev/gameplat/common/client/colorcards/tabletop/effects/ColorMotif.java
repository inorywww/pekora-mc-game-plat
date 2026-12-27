package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 桌面变色用完整徽记，风卷中用更小的碎片。横向连续的同色像素只绘制一次。 */
enum ColorMotif {
    FLAME(0xDF3725, 0xFF7631, 0xFFCF43, 0xFFFFCA,
            "....1....",
            "....11...",
            "...121...",
            "...1221.1",
            ".112221.1",
            ".12232211",
            "112333221",
            "123343321",
            "123444321",
            ".1234321.",
            "..12221.."),
    SUN(0xDE831D, 0xFFBC25, 0xFFE551, 0xFFFFB4,
            ".....3.....",
            ".3...2...3.",
            "..2.....2..",
            "....333....",
            "...34443...",
            "32.34443.23",
            "...23332...",
            "....122....",
            "..2.....2..",
            ".3...2...3.",
            ".....3....."),
    WHEAT(0xA76418, 0xED9F16, 0xFFDB48, 0xFFFFA1,
            "...4...",
            "...3...",
            ".4.2.4.",
            ".34143.",
            "...2...",
            "43.2.34",
            ".33132.",
            "...2...",
            ".32123.",
            "...1...",
            "...1..."),
    WAVE(0x135EB4, 0x168AF1, 0x51D9FF, 0xE6FFFF,
            "....4444...",
            "...433344..",
            "..4322444..",
            "..3221..4..",
            ".43211....4",
            ".32211...43",
            "43222114432",
            ".222233322.",
            "..1111111.."),
    DROP(0x155ABA, 0x1B8AFF, 0x52D9FF, 0xE8FFFF,
            "...3...",
            "...3...",
            "..332..",
            "..342..",
            ".34432.",
            "3443322",
            "3322221",
            ".22111.",
            "..111.."),
    CLOVER(0x177238, 0x44AF36, 0x8EE54C, 0xEBFF91,
            "...33.33...",
            "...34332...",
            "....232....",
            "33..222..33",
            "3432.4.2343",
            ".332444222.",
            "2322.4.2221",
            "12..222..11",
            "....2311...",
            "...33221...",
            "...22.21..."),
    LEAF(0x1F7737, 0x45B235, 0x99D841, 0xE6FF80,
            "......3",
            "...3332",
            "..33422",
            ".334222",
            ".342221",
            "342221.",
            "42211..",
            "121....",
            "1......");

    private record Strip(float x, float y, float right, int rgb) {}

    private final List<Strip> strips = new ArrayList<>();

    ColorMotif(int dark, int body, int mid, int glint, String... rows) {
        int[] palette = {dark, body, mid, glint};
        for (int j = 0; j < rows.length; j++) {
            var row = rows[j];
            for (int i = 0; i < row.length();) {
                char pixel = row.charAt(i);
                int start = i++;
                while (i < row.length() && row.charAt(i) == pixel) i++;
                if (pixel == '.') continue;
                float half = row.length() * .5f;
                strips.add(new Strip(start - half, rows.length * .5f - j - 1, i - half, palette[pixel - '1']));
            }
        }
    }

    static ColorMotif bloom(CardColor color) {
        return switch (color) {
            case RED -> FLAME;
            case YELLOW -> SUN;
            case BLUE -> WAVE;
            case GREEN -> CLOVER;
            case NONE -> throw new IllegalArgumentException("Expected confirmed color");
        };
    }

    static ColorMotif fragment(CardColor color) {
        return switch (color) {
            case RED -> FLAME;
            case YELLOW -> WHEAT;
            case BLUE -> DROP;
            case GREEN -> LEAF;
            case NONE -> throw new IllegalArgumentException("Expected clear color");
        };
    }

    void draw(PoseStack pose, VertexConsumer out, int light, int overlay, Vec3 center,
              double angle, double roll, float pixel, int alpha) {
        if (alpha <= 4 || pixel <= 0) return;
        pose.pushPose();
        try {
            pose.translate(center.x, center.y, center.z);
            // 面朝四周的座位，略向桌心仰起。双面绘制，从对家也能看到图案。
            pose.mulPose(Axis.YP.rotation((float) (Math.PI / 2 - angle)));
            pose.mulPose(Axis.XP.rotation(-.24f));
            pose.mulPose(Axis.ZP.rotation((float) roll));
            pose.scale(pixel, pixel, pixel);
            var frame = pose.last();
            for (var strip : strips) {
                float x = strip.x(), y = strip.y(), right = strip.right();
                EffectGeometry.billboardQuad(frame, out, light, overlay, x, y, right, y, right, y + 1, x, y + 1,
                        (alpha << 24) | strip.rgb());
            }
        } finally {
            pose.popPose();
        }
    }
}
