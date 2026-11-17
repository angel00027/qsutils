package org.qs.qsutils.ads;

import org.bukkit.Location;
import org.bukkit.block.BlockFace;

import java.util.*;

public class AdDisplay {

    private String id;
    private Location pos1;
    private Location pos2;
    private ResizeMode resizeMode = ResizeMode.SMART;
    private BlockFace facing;
    private long renderVersion = 0;
    private Map<String, AdManager.ButtonConfig> buttons = new HashMap<>();
    private int ticks = 0;
    private long cooldown;
    private String cooldownRaw = "5s";
    private long cooldownMillis = 2000L;

    private List<String> images = new ArrayList<>();
    private String category = "default";
    private final Set<UUID> spawnedFrames = new HashSet<>();

    // Lista crítica indexada 1:1 por posición estática en el muro
    private List<UUID> imageFrames = new ArrayList<>();
    private final List<UUID> buttonFrames = new ArrayList<>();

    private long nextSwitch = 0L;
    private int currentPage = 0;
    private String interval = "5m";
    private double pricePerMinute = 10.0;
    private boolean buyable = true;

    public AdDisplay(String id, Location pos1, Location pos2, BlockFace facing) {
        this.id = id;
        this.pos1 = pos1;
        this.pos2 = pos2;
        this.facing = facing;
    }

    public long nextRenderVersion() {
        return ++renderVersion;
    }

    public long getRenderVersion() {
        return renderVersion;
    }

    public String getId() {
        return id;
    }

    public Location getPos1() {
        return pos1;
    }

    public Location getPos2() {
        return pos2;
    }

    public BlockFace getFacing() {
        return facing;
    }

    public List<String> getImages() {
        return images;
    }

    public void setImages(List<String> images) {
        this.images = images;
    }

    public double getPricePerMinute() {
        return pricePerMinute;
    }

    public void setPricePerMinute(double pricePerMinute) {
        this.pricePerMinute = pricePerMinute;
    }

    public boolean isBuyable() {
        return buyable;
    }

    public void setBuyable(boolean buyable) {
        this.buyable = buyable;
    }

    public Map<String, AdManager.ButtonConfig> getButtons() {
        return buttons;
    }

    public String getCategory() {
        return category;
    }

    public ResizeMode getResizeMode() {
        return resizeMode;
    }

    public void setResizeMode(ResizeMode resizeMode) {
        this.resizeMode = resizeMode;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public List<UUID> getImageFrames() {
        return imageFrames;
    }

    // =====================================================
    // 🔥 EL METODO QUE TE FALTABA PARA EL ADMANAGER OPTIMIZADO
    // =====================================================
    public void setImageFrames(List<UUID> imageFrames) {
        this.imageFrames = imageFrames;
    }

    public List<UUID> getButtonFrames() {
        return buttonFrames;
    }

    public Set<UUID> getSpawnedFrames() {
        return spawnedFrames;
    }

    public int getTicks() {
        return ticks;
    }

    public void setTicks(int ticks) {
        this.ticks = ticks;
    }

    public long getCooldown() {
        return cooldown;
    }

    public void setCooldown(long cooldown) {
        this.cooldown = cooldown;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void setCurrentPage(int currentPage) {
        this.currentPage = currentPage;
    }

    public int getTotalPages() {
        return images == null ? 0 : images.size();
    }

    public String getCooldownRaw() {
        return cooldownRaw;
    }

    public void setCooldownRaw(String cooldownRaw) {
        this.cooldownRaw = cooldownRaw;
    }

    public long getCooldownMillis() {
        return cooldownMillis;
    }

    public void setCooldownMillis(long cooldownMillis) {
        this.cooldownMillis = cooldownMillis;
    }

    public void reset() {
        this.ticks = 0;
        this.currentPage = 0;
        this.renderVersion++;
    }

    // =====================================================
    // PAGE SYSTEM (CON PROTECCIÓN ANTIDESBORDAMIENTO)
    // =====================================================

    public void nextPage() {
        if (images.isEmpty()) return;
        currentPage++;
        if (currentPage >= images.size()) {
            currentPage = 0;
        }
    }

    public void prevPage() {
        if (images.isEmpty()) return;
        currentPage--;
        if (currentPage < 0) {
            currentPage = images.size() - 1;
        }
    }

    public String getCurrentImage() {
        if (images == null || images.isEmpty()) {
            return null;
        }
        // Normalización rápida por si el índice quedó desfasado asíncronamente
        if (currentPage >= images.size() || currentPage < 0) {
            currentPage = 0;
        }
        return images.get(currentPage);
    }

    public String getCurrentImageSafe() {
        String img = getCurrentImage();
        return img != null ? img : "";
    }

    // =====================================================
    // POSITION
    // =====================================================

    public void setPos1(Location pos1) {
        this.pos1 = pos1;
    }

    public void setPos2(Location pos2) {
        this.pos2 = pos2;
    }

    public void setFacing(BlockFace facing) {
        this.facing = facing;
    }

    // =====================================================
    // INTERVAL
    // =====================================================

    private int intervalTicks = 100; // Valor por defecto (5 segundos * 20 ticks)

    public void setInterval(String interval) {
        this.interval = interval;
        // 🔥 Parseas el String UNA SOLA VEZ aquí, no en el bucle del Timer
        this.intervalTicks = org.qs.qsutils.util.TimeParser.parseToTicks(interval);
    }

    public int getIntervalTicks() {
        // Si por alguna razón da 0 o negativo, ponemos un salvaguardas de 5 segundos
        return this.intervalTicks <= 0 ? 100 : this.intervalTicks;
    }
    public String getInterval() {
        return interval;
    }


    // =====================================================
    // REAL TIME SWITCH
    // =====================================================

    public long getNextSwitch() {
        return nextSwitch;
    }

    public void setNextSwitch(long nextSwitch) {
        this.nextSwitch = nextSwitch;
    }
}