package org.qs.qsutils.codes;

import java.util.List;

public class EventCodeData {

    private final String eventName;
    private final List<String> actions;
    private final List<String> codes;
    private final int maxUses;
    // reutilizable por varios jugadores
    private final boolean reusable;

    // si el evento está habilitado (sus códigos pueden canjearse)
    private final boolean enabled;

    // aparece en /code generate all
    private final boolean includeInAll;

    // probabilidad
    private final int weight;

    public EventCodeData(String eventName,
                         List<String> actions,
                         List<String> codes,
                         boolean reusable,
                         boolean includeInAll,
                         int weight,
                         int maxUses,
                         boolean enabled) {

        this.eventName = eventName;
        this.actions = actions;
        this.codes = codes;
        this.reusable = reusable;
        this.includeInAll = includeInAll;
        this.weight = weight;
        this.maxUses = maxUses;
        this.enabled = enabled;
    }

    public String getEventName() {
        return eventName;
    }

    public List<String> getActions() {
        return actions;
    }

    public List<String> getCodes() {
        return codes;
    }

    public boolean isReusable() {
        return reusable;
    }

    public boolean isIncludeInAll() {
        return includeInAll;
    }

    public int getMaxUses() {
        return maxUses;
    }
    public int getWeight() {
        return weight;
    }

    public boolean isEnabled() {
        return enabled;
    }
}