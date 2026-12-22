package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyPhase;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AttackPreviewTest {
    @Test
    public void onlyAddedCardsPopAndNeverOnTransferOrAcceptance() {
        for (int n : new int[] {0, 2, 4}) {
            var sent = new PenaltyEffect(PenaltyPhase.SEND, 1, 2, 8, 8 + n, 0, n > 0, .3f);
            assertEquals(n, PileRenderer.previewCount(sent));
        }
        assertEquals(0, PileRenderer.previewCount(new PenaltyEffect(PenaltyPhase.ACCEPT, 2, -1, 0, 4, 4, false, .3f)));
    }
}
