package org.qs.qsutils.ads;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SelectionManager {

    private final Map<UUID, AdSelection> selections =
            new HashMap<>();

    public AdSelection getSelection(UUID uuid) {

        return selections.computeIfAbsent(
                uuid,
                k -> new AdSelection()
        );
    }

    public void remove(UUID uuid) {
        selections.remove(uuid);
    }
}