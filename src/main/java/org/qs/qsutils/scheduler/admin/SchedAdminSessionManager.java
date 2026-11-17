package org.qs.qsutils.scheduler.admin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class SchedAdminSessionManager {

    private final Map<UUID, SchedAdminSession> sessions = new ConcurrentHashMap<>();

    public void setSession(UUID uuid, SchedAdminSession session) {
        sessions.put(uuid, session);
    }

    public SchedAdminSession getSession(UUID uuid) {
        return sessions.get(uuid);
    }

    public boolean hasSession(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    public void removeSession(UUID uuid) {
        sessions.remove(uuid);
    }
}
