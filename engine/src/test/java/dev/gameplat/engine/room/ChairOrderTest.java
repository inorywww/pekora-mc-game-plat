package dev.gameplat.engine.room;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import org.junit.Test;

import java.util.stream.IntStream;

import static org.junit.Assert.*;

public class ChairOrderTest {
    @Test
    public void mapsArbitraryNumbersAndKeepsAnIndependentCopy() {
        int[] positions = {3, 0, 4, 1, 2};
        var order = new ChairOrder(positions);
        positions[0] = 0;
        assertEquals(3, order.at(0));
        for (int i = 0; i < order.size(); i++) assertEquals(i, order.rank(order.at(i)));
        assertEquals(2, order.clockwiseSteps(2, 0));
        assertEquals(3, order.clockwiseSteps(0, 2));
        assertEquals(0, order.clockwiseSteps(1, 1));
        assertTrue(order.acceptsMask(0b10001));
        assertFalse(order.acceptsMask(0b100000));
        assertFalse(order.acceptsMask(-1));
        assertTrue(new ChairOrder(IntStream.range(0, 32).toArray()).acceptsMask(-1));
    }

    @Test
    public void rejectsUnencodableOrdersAndIndices() {
        assertThrows(IllegalArgumentException.class, ChairOrder::new);
        assertThrows(IllegalArgumentException.class, () -> new ChairOrder(0, 0));
        assertThrows(IllegalArgumentException.class, () -> new ChairOrder(0, 2));
        assertThrows(IllegalArgumentException.class, () -> new ChairOrder(-1));
        assertThrows(IllegalArgumentException.class, () -> new ChairOrder(IntStream.range(0, 33).toArray()));
        assertThrows(IllegalArgumentException.class, () -> ColorCards.CHAIRS.rank(8));
        assertThrows(IllegalArgumentException.class, () -> Doudizhu.CHAIRS.at(-1));
    }

    @Test
    public void physicalChairsAreIndependentOfPlayerLimits() {
        assertEquals(3, Doudizhu.GAME.maxPlayers());
        assertEquals(4, Doudizhu.CHAIRS.size());
        assertTrue(Doudizhu.CHAIRS.acceptsMask(15));
        assertFalse(Doudizhu.CHAIRS.acceptsMask(16));
        assertArrayEquals(new int[]{0, 4, 1, 5, 2, 6, 3, 7},
                IntStream.range(0, 8).map(ColorCards.CHAIRS::at).toArray());
    }
}
