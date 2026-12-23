package dev.gameplat.forge.compat.ftbteams;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;

public class FtbTeamsBridgeTest {
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private final Object server = new Object();
    private final Teams teams = new Teams(server);
    private FtbTeamsBridge bridge;

    @Before
    public void bindBeforeTeamsInitializes() throws Exception {
        Entry.reads = 0;
        Entry.instance = null;
        bridge = new FtbTeamsBridge(Entry.class);
    }

    @After
    public void clearApi() {
        Entry.instance = null;
    }

    @Test
    public void earlyRegistrationAndFirstQueryDoNotDisableLaterLookups() {
        assertEquals(0, Entry.reads);
        assertFalse(allowed());
        Entry.instance = new Api();
        assertFalse(allowed());
        assertEquals(0, Entry.instance.managerReads);
        Entry.instance.loaded = true;
        assertFalse(allowed());
        installTeams();
        assertTrue(allowed());
    }

    @Test
    public void joiningSwitchingAndLeavingAffectTheNextCheck() {
        installTeams();
        teams.members.clear();
        assertFalse(allowed());
        teams.members.put(FIRST, "a");
        assertFalse(allowed());
        teams.members.put(SECOND, "b");
        assertFalse(allowed());
        teams.members.put(SECOND, "a");
        assertTrue(allowed());
        teams.members.remove(FIRST);
        assertFalse(allowed());
    }

    @Test
    public void stoppedOrReplacedManagerCannotAuthorizeAnotherWorld() {
        installTeams();
        assertTrue(allowed());
        Entry.instance.loaded = false;
        assertFalse(allowed());
        Entry.instance.loaded = true;
        Object other = new Object();
        assertFalse(bridge.areTeammates(null, FIRST, SECOND));
        assertFalse(bridge.areTeammates(other, FIRST, SECOND));
        var replacement = new Teams(other);
        replacement.members.putAll(teams.members);
        Entry.instance.manager = replacement;
        assertFalse(allowed());
        assertTrue(bridge.areTeammates(other, FIRST, SECOND));
    }

    @Test
    public void transientFailureNeverReusesAnEarlierGrant() {
        installTeams();
        assertTrue(allowed());
        teams.fail = true;
        assertFalse(allowed());
        assertFalse(allowed());
        teams.fail = false;
        assertTrue(allowed());
        Entry.instance = null;
        assertFalse(allowed());
    }

    private void installTeams() {
        teams.members.put(FIRST, "a");
        teams.members.put(SECOND, "a");
        Entry.instance = new Api();
        Entry.instance.loaded = true;
        Entry.instance.manager = teams;
    }

    private boolean allowed() {
        return bridge.areTeammates(server, FIRST, SECOND);
    }

    // 模拟公开签名和两个独立的初始化时机，避免把可选模组加入工程依赖。
    public static final class Entry {
        static Api instance;
        static int reads;

        public static Api api() { reads++; return instance; }
    }

    public static final class Api {
        boolean loaded;
        int managerReads;
        Manager manager;

        public boolean isManagerLoaded() { return loaded; }
        public Manager getManager() { managerReads++; return manager; }
    }

    public interface Manager {
        Object getServer();
        boolean arePlayersInSameTeam(UUID first, UUID second);
    }

    private static final class Teams implements Manager {
        final Object server;
        final Map<UUID, String> members = new HashMap<>();
        boolean fail;

        Teams(Object server) { this.server = server; }

        public Object getServer() { return server; }

        public boolean arePlayersInSameTeam(UUID first, UUID second) {
            if (fail) throw new IllegalStateException("temporary failure");
            String team = members.get(first);
            return team != null && team.equals(members.get(second));
        }
    }
}
