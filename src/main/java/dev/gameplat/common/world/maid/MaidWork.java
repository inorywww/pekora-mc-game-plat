package dev.gameplat.common.world.maid;

import dev.gameplat.common.world.seat.SeatEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/** 公共层只持有原版实体。未安装可选扩展时不认领任何生物，也不启动寻路。 */
public final class MaidWork {
    private static Predicate<Mob> selected = mob -> false;
    private static Function<Level, SeatEntity> create = level -> null;
    private record Search(long next, boolean seeking) {}
    private static final Map<Mob, Search> SEARCHES = new WeakHashMap<>();

    private MaidWork() {}

    public static void install(Predicate<Mob> isSelected, Function<Level, SeatEntity> createMount) {
        selected = isSelected;
        create = createMount;
    }

    public static boolean active(@Nullable Mob mob) {
        return mob != null && mob.isAlive() && selected.test(mob);
    }

    public static void seek(ServerLevel level, Mob mob) {
        long now = level.getGameTime();
        var last = SEARCHES.get(mob);
        if (last != null && last.next() > now) return;
        SEARCHES.put(mob, new Search(now + 8, MaidNavigation.seek(level, mob, create)));
    }

    public static boolean seekingSeat(Mob mob) {
        var last = SEARCHES.get(mob);
        return last != null && last.seeking() && last.next() > mob.level().getGameTime();
    }

    public static String name(Mob mob) {
        String name = mob.getName().getString().strip();
        if (name.isEmpty()) name = mob.getType().getDescription().getString();
        if (name.length() <= 32) return name;
        return name.substring(0, Character.isHighSurrogate(name.charAt(31)) ? 31 : 32);
    }
}
