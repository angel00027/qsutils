package org.qs.qsutils.ads;

import org.bukkit.Location;
import org.bukkit.World;

public class AdSelection {

    private Location pos1;
    private Location pos2;

    public Location getPos1() {
        return pos1;
    }

    public void setPos1(Location pos1) {
        this.pos1 = pos1;
    }

    public Location getPos2() {
        return pos2;
    }

    public void setPos2(Location pos2) {
        this.pos2 = pos2;
    }

    public boolean isComplete() {
        return pos1 != null && pos2 != null;
    }

    // =====================================================
    // 🔥 FIX CLAVE: NORMALIZACIÓN REAL
    // =====================================================
    public void normalize() {

        if (!isComplete()) return;

        World w = pos1.getWorld();
        if (w == null || !w.equals(pos2.getWorld())) return;

        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());

        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());

        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());

        // mantener mismo mundo
        pos1 = new Location(w, minX, minY, minZ);
        pos2 = new Location(w, maxX, maxY, maxZ);
    }
}