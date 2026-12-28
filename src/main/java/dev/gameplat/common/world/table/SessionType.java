package dev.gameplat.common.world.table;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.stats.ColorCardsAccounting;
import dev.gameplat.common.game.doudizhu.persistence.DoudizhuNbt;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.stats.DoudizhuAccounting;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.common.game.texasholdem.persistence.HoldemNbt;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** 同一游戏的开局、读写和记账共用一个会话类型。服务端接线不引用客户端类。 */
final class SessionType<S extends SeatSession> {
    private static final Map<GameId, SessionType<?>> TYPES = BuiltInGames.REGISTRY.bind(Map.of(
            ColorCards.GAME, new SessionType<>(ColorCardsSession.class, ColorCardsSession::start,
                    ColorCardsNbt::restore, ColorCardsNbt::write, ColorCardsSession::whenResultReady,
                    (server, result) -> ColorCardsAccounting.forServer(server).settle(result)),
            Doudizhu.GAME, new SessionType<>(DoudizhuSession.class, DoudizhuSession::start,
                    DoudizhuNbt::read, DoudizhuNbt::write, DoudizhuSession::whenResultReady,
                    (server, result) -> DoudizhuAccounting.forServer(server).settle(result)),
            TexasHoldem.GAME, new SessionType<>(HoldemSession.class, HoldemSession::start,
                    HoldemNbt::read, HoldemNbt::write, HoldemSession::whenResultReady,
                    (server, result) -> HoldemAccounting.forServer(server).settle(result))));

    static Optional<SessionType<?>> find(GameId id) {
        return Optional.ofNullable(TYPES.get(id));
    }

    @FunctionalInterface
    private interface Starter<S> {
        S start(UUID tableId, List<Member> members, Map<UUID, String> names, ComputerRoster computers,
                long seed, Runnable settled, Runnable dirty);
    }

    @FunctionalInterface
    private interface Reader<S> {
        S read(UUID tableId, CompoundTag tag, LongSupplier clock, Runnable settled, Runnable dirty)
                throws SnapshotException;
    }

    private final Class<S> type;
    private final Starter<S> starter;
    private final Reader<S> reader;
    private final Function<S, CompoundTag> writer;
    private final BiConsumer<S, Consumer<S>> listen;
    private final BiConsumer<MinecraftServer, S> settle;

    private SessionType(Class<S> type, Starter<S> starter, Reader<S> reader, Function<S, CompoundTag> writer,
                        BiConsumer<S, Consumer<S>> listen, BiConsumer<MinecraftServer, S> settle) {
        this.type = type;
        this.starter = starter;
        this.reader = reader;
        this.writer = writer;
        this.listen = listen;
        this.settle = settle;
    }

    S start(UUID tableId, List<Member> members, Map<UUID, String> names, ComputerRoster computers,
            long seed, Runnable settled, Runnable dirty) {
        return starter.start(tableId, members, names, computers, seed, settled, dirty);
    }

    S read(UUID tableId, CompoundTag tag, LongSupplier clock, Runnable settled, Runnable dirty)
            throws SnapshotException {
        return reader.read(tableId, tag, clock, settled, dirty);
    }

    CompoundTag write(SeatSession session) {
        return writer.apply(type.cast(session));
    }

    /** 区块读档等到 onLoad 再接回记账。是否已有结果由具体会话判定。 */
    void trackResult(SeatSession session, MinecraftServer server) {
        listen.accept(type.cast(session), result -> {
            try {
                settle.accept(server, result);
            } catch (RuntimeException ex) {
                LogUtils.getLogger().error("Failed to process {} settlement {}", type.getSimpleName(), result.roundId(), ex);
            }
        });
    }
}
