package dev.gameplat.common.client.colorcards.tabletop.render;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.AnnouncedOne;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.event.PublicAction.RoundEnded;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class AnnounceAndEndAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 28);
    private static final UUID ROUND_A = new UUID(52, 280);
    private static final UUID ROUND_B = new UUID(52, 281);

    @Test
    public void drawCancelsAnnouncementEvenWhenFlightIsStillQueued() {
        var playback = new TabletopPlayback();
        playback.receive(playing(ROUND_A, 20, 2, 5, 80, 1, BLUE, NUMBER, 5, Optional.empty()), List.of(), 0);
        playback.receive(playing(ROUND_A, 30, 1, 5, 80, 2, BLUE, NUMBER, 6, Optional.empty()),
                List.of(new PublicAction(List.of(new Played(20, BLUE, NUMBER, 6), new AnnouncedOne(20)))), 0);
        assertTrue(playback.scene(400).announceNotice().isPresent());
        playback.receive(playing(ROUND_A, 30, 2, 5, 79, 2, BLUE, NUMBER, 6, Optional.empty()),
                List.of(new PublicAction(List.of(new Drew(20, 1)))), 500);
        var scene = playback.scene(501);
        assertTrue(scene.announceNotice().isEmpty());
        assertFalse(HandBackRenderer.showsLastCardGlow(playback.latest(), scene, scene.hands().get(0)));
    }

    @Test
    public void lastCardGlowsAndShows1500msNoticeCoexistingWithComboUntilDrawClearsIt() {
        // 1) 开局发牌阶段即使刚发到第 1 张落地（t=260ms），也绝不误亮报单金光。
        var dealPlayback = new TabletopPlayback();
        var opened = playing(ROUND_A, 20, 7, 7, 80, 1, RED, NUMBER, 5, Optional.empty());
        dealPlayback.receive(opened, List.of(), 0, true);
        var dealing = dealPlayback.scene(260);
        assertEquals(0, dealing.piles().discardSize());
        assertEquals(1, dealing.hands().get(0).count());
        for (var hand : dealing.hands()) {
            assertFalse("开局发牌期间不得亮起报单金光",
                    HandBackRenderer.showsLastCardGlow(dealPlayback.latest(), dealing, hand));
        }

        // 2) 对局中同色顺子减至 1 张并报单：中央组合提示与席位报单提示共存，报单提示持续 1500ms（尾段 300ms 淡出）。
        var playback = new TabletopPlayback();
        var s0 = playing(ROUND_A, 20, 4, 5, 80, 1, BLUE, NUMBER, 8, Optional.empty());
        var sOne = playing(ROUND_A, 30, 1, 5, 80, 4, BLUE, NUMBER, 5, Optional.empty());
        playback.receive(s0, List.of(), 0);
        playback.receive(sOne, List.of(new PublicAction(List.of(
                new Played(20, BLUE, NUMBER, 7),
                new Played(20, BLUE, NUMBER, 6),
                new Played(20, BLUE, NUMBER, 5),
                new AnnouncedOne(20)))), 0);

        // 3 张组合在 0..460ms 落完，AnnouncedOne 从 t=460ms 开始，1500ms 余辉至 t=1960ms。
        var mid = playback.scene(600);
        assertTrue("同动作报单不打断中央组合提示", mid.comboNotice().isPresent());
        var notice = mid.announceNotice().orElseThrow();
        assertEquals(0, notice.chair());
        assertEquals(1.0f, notice.alpha(), 1e-4f);
        assertTrue("剩 1 张手牌时点亮最后一张泛金",
                HandBackRenderer.showsLastCardGlow(playback.latest(), mid, mid.hands().get(0)));
        assertFalse(HandBackRenderer.showsLastCardGlow(playback.latest(), mid, mid.hands().get(1)));

        var label = (TranslatableContents) NoticeRenderer.announceWorldLabel().getContents();
        assertEquals("gui.pekora_game_plat.color_cards.announce_one_world", label.getKey());

        // 尾段 300ms（t=1810，已过 1350ms）平滑淡出到 0.5；t=1960 提示消失，但常驻泛金仍保留。
        var fading = playback.scene(1_810);
        assertEquals(0.5f, fading.announceNotice().orElseThrow().alpha(), 1e-3f);
        var steadyOne = playback.scene(2_000);
        assertTrue(steadyOne.announceNotice().isEmpty());
        assertTrue("报单提示结束后仍保留最后一张常驻泛金直至不再单张",
                HandBackRenderer.showsLastCardGlow(playback.latest(), steadyOne, steadyOne.hands().get(0)));

        // 3) 报单席摸牌补回 2 张：泛金与提示全部立即清除。
        var sTwo = playing(ROUND_A, 30, 2, 5, 79, 4, BLUE, NUMBER, 5, Optional.empty());
        playback.receive(sTwo, List.of(new PublicAction(List.of(new Drew(20, 1)))), 2_100);
        var afterDraw = playback.scene(2_400);
        assertTrue(afterDraw.announceNotice().isEmpty());
        assertFalse("补牌变为 2 张后立即清除最后一张泛金",
                HandBackRenderer.showsLastCardGlow(playback.latest(), afterDraw, afterDraw.hands().get(0)));
    }

    @Test
    public void victoryPlays1000msGoldRingForWinnerAndClearsInRoundEffects() {
        var playback = new TabletopPlayback();
        var sOne = playing(ROUND_A, 20, 1, 4, 80, 3, RED, NUMBER, 7,
                Optional.of(new PublicTurn.Bolt(4, RED, false)));
        var settled = new ColorCardsTabletop(TABLE_ID, ROUND_A, Phase.SETTLED,
                new PublicPiles(80, 4, NUMBER, 5, RED, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 0),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 4)),
                Optional.empty());

        playback.receive(sOne, List.of(), 0);
        playback.receive(settled, List.of(new PublicAction(List.of(
                new Played(20, RED, NUMBER, 5),
                new RoundEnded(OptionalInt.of(20))))), 0);

        // 300..1300ms：精确 1000ms 胜利金环指向赢家椅位 0，清除雷球与泛金。
        assertEquals(1_000, playback.sample(300).orElseThrow().durationMillis());
        var celebrating = playback.scene(800);
        var end = celebrating.roundEndEffect().orElseThrow();
        assertEquals(OptionalInt.of(0), end.winnerChair());
        assertEquals(0.5f, end.progress(), 1e-4f);
        assertTrue(celebrating.lightning().isEmpty());
        assertTrue(celebrating.announceNotice().isEmpty());
        for (var hand : celebrating.hands()) {
            assertFalse(HandBackRenderer.showsLastCardGlow(playback.latest(), celebrating, hand));
        }

        // 1300ms 后动画结束，保持终局静态桌面无残留。
        var done = playback.scene(1_300);
        assertTrue(done.roundEndEffect().isEmpty());
        assertTrue(done.lightning().isEmpty());
    }

    @Test
    public void stalemateDrawEndsWithoutWinnerChair() {
        var playback = new TabletopPlayback();
        var before = playing(ROUND_A, 20, 2, 1, 0, 20, GREEN, NUMBER, 9, Optional.empty());
        var drawSettled = new ColorCardsTabletop(TABLE_ID, ROUND_A, Phase.SETTLED,
                new PublicPiles(0, 20, NUMBER, 9, GREEN, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 2),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 1)),
                Optional.empty());

        playback.receive(before, List.of(), 0);
        playback.receive(drawSettled, List.of(new PublicAction(List.of(
                new RoundEnded(OptionalInt.empty())))), 0);

        assertEquals(1_000, playback.sample(0).orElseThrow().durationMillis());
        var mid = playback.scene(500);
        var end = mid.roundEndEffect().orElseThrow();
        assertTrue("平局终局不得指向任何赢家椅位", end.winnerChair().isEmpty());
        assertEquals(0.5f, end.progress(), 1e-4f);
        for (var hand : mid.hands()) {
            assertFalse("平局终局后不再显示单张泛金",
                    HandBackRenderer.showsLastCardGlow(playback.latest(), mid, hand));
        }
    }

    @Test
    public void restartNewRoundAndPauseInterruptClearPreviousEffects() {
        var playback = new TabletopPlayback();
        var sOne = playing(ROUND_A, 20, 1, 4, 80, 3, RED, NUMBER, 7, Optional.empty());
        var settled = new ColorCardsTabletop(TABLE_ID, ROUND_A, Phase.SETTLED,
                new PublicPiles(80, 4, NUMBER, 5, RED, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 0),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 4)),
                Optional.empty());

        playback.receive(sOne, List.of(), 0);
        playback.receive(settled, List.of(new PublicAction(List.of(
                new Played(20, RED, NUMBER, 5),
                new RoundEnded(OptionalInt.of(20))))), 0);
        assertTrue(playback.scene(600).roundEndEffect().isPresent());

        // 同桌原桌重开（roundId 切换至 ROUND_B 且 newDeal=true）：立刻清空上一局胜利金环、报单与旧状态。
        var restarted = playing(ROUND_B, 20, 7, 7, 94, 1, YELLOW, NUMBER, 3, Optional.empty());
        playback.receive(restarted, List.of(), 700, true);
        var fresh = playback.scene(700);
        assertTrue(fresh.roundEndEffect().isEmpty());
        assertTrue(fresh.announceNotice().isEmpty());
        assertTrue(fresh.lightning().isEmpty());
        assertEquals("重开应立即进入新局发牌，弃牌堆尚未翻开", 0, fresh.piles().discardSize());
        assertFalse(fresh.flights().isEmpty());

        // 报单提示中途暂停/中断：提示立刻清空；暂停时仍保留最后一张常驻标识（脉动冻结）。
        var p2 = new TabletopPlayback();
        var sBefore = playing(ROUND_B, 20, 2, 5, 80, 2, RED, NUMBER, 4, Optional.empty());
        var sAfter = playing(ROUND_B, 30, 1, 5, 80, 3, RED, NUMBER, 6, Optional.empty());
        p2.receive(sBefore, List.of(), 0);
        p2.receive(sAfter, List.of(new PublicAction(List.of(
                new Played(20, RED, NUMBER, 6),
                new AnnouncedOne(20)))), 0);
        assertTrue(p2.scene(400).announceNotice().isPresent());

        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_B, Phase.PAUSED,
                sAfter.piles(), sAfter.hands(), sAfter.turn());
        p2.receive(paused, List.of(), 450);
        var pausedScene = p2.scene(450);
        assertTrue(pausedScene.announceNotice().isEmpty());
        assertTrue(HandBackRenderer.showsLastCardGlow(p2.latest(), pausedScene, pausedScene.hands().get(0)));

        p2.interrupt();
        assertTrue(p2.scene(500).announceNotice().isEmpty());
        assertTrue(p2.scene(500).roundEndEffect().isEmpty());
    }

    private static ColorCardsTabletop playing(UUID roundId, int actingSeat, int count0, int count1,
                                              int stock, int discard, CardColor faceColor, CardKind kind,
                                              int number, Optional<PublicTurn.Bolt> bolt) {
        return new ColorCardsTabletop(TABLE_ID, roundId, Phase.PLAYING,
                new PublicPiles(stock, discard, kind, number, faceColor, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), count0),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), count1)),
                Optional.of(new PublicTurn(actingSeat, false, true, 0, bolt)));
    }
}
