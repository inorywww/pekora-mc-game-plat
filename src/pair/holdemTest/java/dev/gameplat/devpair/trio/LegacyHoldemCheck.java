package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.persistence.HoldemNbt;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.texasholdem.HandResult.Change;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemReference;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.NbtIo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 阶段 11 实测的五份 v1 桌档。只读原件，在内存中续玩，绝不挂入新世界账本。 */
final class LegacyHoldemCheck {
    private static final UUID TABLE = UUID.fromString("8520e2c9-dca8-45f2-958c-3c8838171827");
    private static final UUID ROUND = UUID.fromString("63d5be25-07ae-4e47-8766-fa5571437413");
    private static final UUID A = new UUID(8, 1), B = new UUID(8, 2), C = new UUID(8, 3);
    private static final List<Member> PLAYERS = List.of(new Member(A, 0, 0), new Member(B, 2, 1), new Member(C, 5, 2));
    private static final Path ARCHIVE = TrioRun.WORLD.getParent().resolveSibling("automation-h9re1");

    private static Path evidence(String name) throws IOException {
        var path = ARCHIVE.resolve(name);
        if (!Files.isRegularFile(path) || !path.toRealPath().equals(path)) {
            throw new IOException("Missing or redirected stage 11 Holdem evidence: " + path);
        }
        return path;
    }

    static void verify() throws IOException {
        TrioRun.verify();
        check("server".equals(TrioRun.ROLE) && !ARCHIVE.equals(TrioRun.WORLD.getParent()), "isolated legacy check");
        check("h9re1".equals(Files.readString(evidence("world/.pekora-trio-test")))
                && "true".equals(Files.readString(evidence("complete"))), "incomplete h9re1 archive");
        var decks = new ArrayList<List<HoldemCard>>();
        for (int hand = 1; hand <= 6; hand++) {
            decks.add(Arrays.stream(Files.readString(evidence("deck-" + hand)).split(","))
                    .map(HoldemCard::fromId).toList());
        }
        for (int point = 1; point <= 5; point++) {
            try {
                verify(point, decks);
            } catch (SnapshotException | RuntimeException | AssertionError ex) {
                throw new IOException("Failed to resume h9re1 before-" + point + ".dat", ex);
            }
        }
        LogUtils.getLogger().info("[5-C] LEGACY PASS h9re1 round={} snapshots=5 decks=6 pools=2910,40 net=-960,-950,1910", ROUND);
    }

    private static void verify(int point, List<List<HoldemCard>> decks) throws IOException, SnapshotException {
        var tag = NbtIo.readCompressed(evidence("before-" + point + ".dat").toFile());
        long oldMs = List.of(18_804, 18_819, 2_000, 0, 2_950).get(point - 1);
        check(tag.getInt("FormatVersion") == 1 && tag.getLong("RemainingMs") == oldMs
                && !tag.contains("ReadySeats") && !tag.contains("RecentActions")
                && tag.getBoolean("ResultNotified") == (point == 5), "unexpected h9re1 source format");
        var now = new AtomicLong();
        var settled = new AtomicInteger();
        var s = HoldemNbt.read(TABLE, tag, now::get, settled::incrementAndGet, () -> {});
        check(s.roundId().equals(ROUND) && s.members().equals(PLAYERS)
                && s.names().equals(Map.of(A, "Alpha", B, "Beta", C, "Gamma")), "old seat bindings");
        // 旧末把总长 6000，已经展示 3050。现行退款、收池、派彩和停留合计 3480。
        long resumedMs = point == 5 ? 430 : oldMs;
        var expected = new HoldemReference(PLAYERS, decks).at(point, resumedMs);
        check(s.paused() && s.match().snapshot().equals(expected.snapshot()), "old deck, betting round or time");
        check(s.updatePresence(A, Presence.SEATED) && s.updatePresence(B, Presence.SEATED), "first returns");
        now.addAndGet(60_000);
        check(s.paused() && !s.tick() && s.match().snapshot().equals(expected.snapshot()), "paused clock");
        check(s.updatePresence(C, Presence.SEATED) && !s.paused(), "last return");
        check(s.match().viewFor(null).equals(expected.viewFor(null)), "public view");
        for (var m : PLAYERS) {
            check(s.match().viewFor(m.playerId()).equals(expected.viewFor(m.playerId())), "private cards or pools");
            check(s.match().decisionFor(m.seatId()).map(BetDecision::amounts)
                    .equals(expected.decisionFor(m.seatId()).map(BetDecision::amounts)), "bet options");
        }
        check(s.match().snapshot().equals(expected.snapshot()) && s.readySeats().isEmpty(), "resume state");
        // 再保存一次只写内存，确认新格式不会二次换算旧时钟或重发筹码。
        var migrated = HoldemNbt.write(s);
        var reread = HoldemNbt.read(TABLE, migrated, now::get, () -> {}, () -> {});
        check(reread.match().snapshot().equals(expected.snapshot())
                && HoldemNbt.write(reread).equals(migrated), "unstable migration");
        switch (point) {
            case 1 -> {
                long stale = Long.parseLong(Files.readString(evidence("token-1")));
                check(!s.submit(B, stale, RAISE, 160) && s.submit(B, s.token(), RAISE, 160), "old raise");
                check(s.match().snapshot().equals(new HoldemReference(PLAYERS, decks).at(2, 45_000).snapshot()),
                        "next decision after old raise");
            }
            case 2 -> {
                check(s.submit(C, s.token(), FOLD, 0) && s.submit(A, s.token(), FOLD, 0), "continue raised hand");
                var result = s.match().viewFor(B).result().orElseThrow();
                check(result.changes().get(1).equals(new Change(160, 140, 60, 40, 1_040)), "raise refund");
            }
            case 3 -> {
                var result = s.match().viewFor(A).result().orElseThrow();
                check(s.match().readingResult() && result.pools().size() == 2
                        && result.pools().get(0).pot().awards().equals(Map.of(2, 2_910))
                        && result.pools().get(1).pot().awards().equals(Map.of(0, 40)), "old showdown awards");
                advance(now, s, 2_000);
                // 新洗的第四手牌序独立，轮庄、余额及起注须与当年的下一站一致。
                var next = new HoldemReference(PLAYERS, decks).at(4, 0);
                check(s.match().showingDeal() && s.match().viewFor(null).equals(next.viewFor(null))
                        && s.match().snapshot().round().equals(next.snapshot().round()), "carry and post blinds once");
            }
            case 4 -> {
                check(s.motion().dealing() && s.time().elapsed() == 350, "old deal progress");
                advance(now, s, s.motion().displayMillis(0) - 350);
                check(s.match().actor().orElseThrow() == 0 && s.match().remainingMillis() == 45_000
                        && s.match().viewFor(null).equals(expected.viewFor(null)), "decision after deal");
            }
            case 5 -> {
                var record = HoldemAccounting.freeze(s).orElseThrow();
                check(record.settlementId().equals(ROUND)
                        && record.results().equals(Map.of(A, -960, B, -950, C, 1_910)), "old match result");
                advance(now, s, resumedMs);
                check(s.match().finished() && !s.tick() && settled.get() == 1
                        && HoldemAccounting.freeze(s).orElseThrow().equals(record), "finish old match once");
            }
        }
        LogUtils.getLogger().info("[5-C] LEGACY h9re1 point={} hand={} phase={} oldMs={} resumedMs={} continued=true",
                point, expected.snapshot().hand(), expected.snapshot().phase(), oldMs, resumedMs);
    }

    private static void advance(AtomicLong now, HoldemSession s, long remaining) {
        now.addAndGet(remaining - 1);
        check(!s.tick(), "advanced early");
        now.incrementAndGet();
        check(s.tick(), "failed to advance");
    }
}
