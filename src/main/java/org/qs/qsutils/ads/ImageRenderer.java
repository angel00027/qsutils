package org.qs.qsutils.ads;

import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.awt.image.BufferedImage;

public class ImageRenderer extends MapRenderer {

    private final BufferedImage image;

    public ImageRenderer(BufferedImage image) {

        // contextual = true
        // evita algunos redraws innecesarios
        super(true);

        this.image = image;
    }

    @Override
    public void render(
            MapView map,
            MapCanvas canvas,
            Player player
    ) {

        if (image == null) {
            return;
        }

        canvas.drawImage(0, 0, image);
    }
}