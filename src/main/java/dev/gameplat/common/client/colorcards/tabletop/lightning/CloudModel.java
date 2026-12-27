package dev.gameplat.common.client.colorcards.tabletop.lightning;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 目标头顶的独立积云。主体、迟滞的云尾和云内微光使用同一采样时刻。 */
final class CloudModel {
    private CloudModel() {}

    static void draw(StormMesh mesh, StormFrame frame, boolean decorate, double viewScale) {
        double form = smooth(.04, .94, frame.summon());
        double opacity = form * (1 - frame.disperse());
        if (opacity <= .005) return;

        double wave = frame.wave();
        var style = frame.style();
        double scale = viewScale * (.44 + .56 * form) * (1 - .48 * frame.disperse());
        double height = style.height() * scale * (1 + .048 * Math.sin(2 * wave));
        double width = style.width() * scale;
        // 传递时仅尾部滞后，云底不偏离落雷原点。缓慢起伏，不做持续自转。
        double lag = .21 * Math.tanh(frame.trail());
        var tail = StormFrame.ray(frame.angle() - Math.PI / 2).scale(lag);
        var local = mesh.local(frame.cloud(), .046 * Math.sin(wave), width, height, tail);
        double glow = CloudCharge.light(frame);
        CloudShell.forDistance(decorate).draw(local, style.level(), wave, glow, opacity);
        if (decorate) CloudCharge.draw(mesh, frame, glow * opacity, scale);
    }
}
