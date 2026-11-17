package org.qs.qsutils.streamer.admin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AdminStreamerSessionManager {

    private final Map<UUID, AdminStreamerSession> sessions =
            new HashMap<>();

    public void createSession(
            UUID uuid,
            AdminStreamerSession session
    ) {

        sessions.put(uuid, session);
    }

    public boolean hasSession(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    public AdminStreamerSession getSession(UUID uuid) {
        return sessions.get(uuid);
    }

    public void removeSession(UUID uuid) {
        sessions.remove(uuid);
    }
}