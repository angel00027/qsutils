package org.qs.qsutils.streamer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class StreamerSetupManager {

    private final Map<UUID, StreamerSetupSession> sessions =
            new HashMap<>();

    public void createSession(
            UUID uuid,
            StreamerSetupSession session
    ) {

        sessions.put(uuid, session);
    }


    private StreamerData getFirstStreamer(StreamerManager manager, String owner) {
        return manager.getStreamers()
                .stream()
                .filter(d -> d.owner().equalsIgnoreCase(owner))
                .findFirst()
                .orElse(null);
    }

    public StreamerSetupSession getSession(UUID uuid) {
        return sessions.get(uuid);
    }

    public boolean hasSession(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    public void removeSession(UUID uuid) {
        sessions.remove(uuid);
    }
}