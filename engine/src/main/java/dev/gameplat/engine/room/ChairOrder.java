package dev.gameplat.engine.room;

/** 顺时针排列的物理椅号。规则自行选择方向和参与者，空位、换人都不改变编号。 */
public final class ChairOrder {
    private final int[] chairs;
    private final int[] ranks;

    public ChairOrder(int... clockwise) {
        if (clockwise.length == 0 || clockwise.length > Integer.SIZE) {
            throw new IllegalArgumentException("Invalid chair mask width: " + clockwise.length);
        }
        chairs = clockwise.clone();
        ranks = new int[chairs.length];
        int seen = 0;
        for (int rank = 0; rank < chairs.length; rank++) {
            int chair = chairs[rank];
            if (!contains(chair) || (seen & (1 << chair)) != 0) {
                throw new IllegalArgumentException("Invalid or duplicate chair: " + chair);
            }
            ranks[chair] = rank;
            seen |= 1 << chair;
        }
    }

    public int size() {
        return chairs.length;
    }

    public boolean contains(int chair) {
        return chair >= 0 && chair < size();
    }

    public boolean acceptsMask(int mask) {
        return size() == Integer.SIZE || mask >>> size() == 0;
    }

    public int rank(int chair) {
        if (!contains(chair)) throw new IllegalArgumentException("Invalid chair: " + chair);
        return ranks[chair];
    }

    public int at(int rank) {
        if (!contains(rank)) throw new IllegalArgumentException("Invalid rank: " + rank);
        return chairs[rank];
    }

    /** 沿桌边经过的位置数，包含中途空椅。反向距离交换起点和终点即可。 */
    public int clockwiseSteps(int from, int to) {
        return Math.floorMod(rank(to) - rank(from), size());
    }
}
