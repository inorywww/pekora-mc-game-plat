package dev.gameplat.common.client.colorcards.screen;

import org.junit.Test;

import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class CardInspectionTest {
    @Test
    public void dwellFollowsPhysicalCardAndResetsOnExit() {
        var tooltip = new CardInspection();
        assertFalse(tooltip.showDescription("a", WILD, 1));
        assertFalse(tooltip.showDescription("a", WILD, 800));
        assertTrue(tooltip.showDescription("a", WILD, 801));
        assertFalse(tooltip.showDescription("b", WILD, 802));
        tooltip.reset();
        assertFalse(tooltip.showDescription("b", WILD, 2000));
        assertFalse(tooltip.showDescription("c", NUMBER, 2100));
        assertFalse(tooltip.showDescription("c", NUMBER, 3000));
    }
}
