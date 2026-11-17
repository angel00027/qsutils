package org.qs.qsutils.codes.admin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CodeAdminSessionManager {

    private final Map<UUID, CodeAdminSession> sessions = new ConcurrentHashMap<>();

    public void setSession(UUID uuid, CodeAdminSession session) {
        sessions.put(uuid, session);
    }

    public CodeAdminSession getSession(UUID uuid) {
        return sessions.get(uuid);
    }

    public boolean hasSession(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    public void removeSession(UUID uuid) {
        sessions.remove(uuid);
    }
}
