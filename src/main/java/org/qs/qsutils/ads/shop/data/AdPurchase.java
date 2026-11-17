package org.qs.qsutils.ads.shop.data;

public class AdPurchase {

    private final String player;
    private final String displayId;
    private final String category;
    private final String image;
    private final double price;
    private final long expireAt;
    private String imageUrl;
    public AdPurchase(String player, String displayId, String category, String image, double price, long expireAt) {
        this.player = player;
        this.displayId = displayId;
        this.category = category;
        this.image = image;
        this.price = price;
        this.expireAt = expireAt;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() > expireAt;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getPlayer() {
        return player;
    }

    public String getDisplayId() {
        return displayId;
    }

    public String getCategory() {
        return category;
    }

    public String getImage() {
        return image;
    }

    public double getPrice() {
        return price;
    }

    public long getExpireAt() {
        return expireAt;
    }
}