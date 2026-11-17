package org.qs.qsutils.ads.shop.data;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AdImageChatSession {

    public static final Map<UUID, Session> waiting = new HashMap<>();

    public static class Session {
        public final String displayId;
        public final int minutes;
        public final double price;

        public final boolean customTime;

        public Session(String displayId, int minutes, double price, boolean customTime) {
            this.displayId = displayId;
            this.minutes = minutes;
            this.price = price;
            this.customTime = customTime;
        }
    }
}