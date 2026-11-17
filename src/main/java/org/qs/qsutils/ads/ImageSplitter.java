package org.qs.qsutils.ads;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public class ImageSplitter {

    public static List<BufferedImage> split(
            BufferedImage original,
            int cols,
            int rows,
            ResizeMode mode
    ) {

        List<BufferedImage> parts =
                new ArrayList<>();

        int canvasWidth =
                cols * 128;

        int canvasHeight =
                rows * 128;

        // =====================================================
        // CREATE CANVAS
        // =====================================================

        BufferedImage canvas =
                new BufferedImage(
                        canvasWidth,
                        canvasHeight,
                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D g =
                canvas.createGraphics();

        // =====================================================
        // HIGH QUALITY
        // =====================================================

        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );

        g.setRenderingHint(
                RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY
        );

        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        g.setRenderingHint(
                RenderingHints.KEY_ALPHA_INTERPOLATION,
                RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY
        );

        g.setRenderingHint(
                RenderingHints.KEY_COLOR_RENDERING,
                RenderingHints.VALUE_COLOR_RENDER_QUALITY
        );

        // =====================================================
        // BACKGROUND
        // =====================================================

        g.setColor(Color.BLACK);

        g.fillRect(
                0,
                0,
                canvasWidth,
                canvasHeight
        );

        // =====================================================
        // RATIOS
        // =====================================================

        double imageRatio =
                (double) original.getWidth()
                        / (double) original.getHeight();

        double canvasRatio =
                (double) canvasWidth
                        / (double) canvasHeight;

        boolean imageHorizontal =
                original.getWidth()
                        >= original.getHeight();

        boolean canvasHorizontal =
                canvasWidth
                        >= canvasHeight;

        int drawWidth = canvasWidth;
        int drawHeight = canvasHeight;

        // =====================================================
        // RESIZE MODES
        // =====================================================

        switch (mode) {

            // =================================================
            // COVER
            // =================================================

            case COVER -> {

                if (imageRatio > canvasRatio) {

                    drawHeight = canvasHeight;

                    drawWidth =
                            (int) Math.round(
                                    canvasHeight * imageRatio
                            );

                } else {

                    drawWidth = canvasWidth;

                    drawHeight =
                            (int) Math.round(
                                    canvasWidth / imageRatio
                            );
                }
            }

            // =================================================
            // CONTAIN
            // =================================================

            case CONTAIN -> {

                if (imageRatio > canvasRatio) {

                    drawWidth = canvasWidth;

                    drawHeight =
                            (int) Math.round(
                                    canvasWidth / imageRatio
                            );

                } else {

                    drawHeight = canvasHeight;

                    drawWidth =
                            (int) Math.round(
                                    canvasHeight * imageRatio
                            );
                }
            }

            // =================================================
            // STRETCH
            // =================================================

            case STRETCH -> {

                drawWidth = canvasWidth;
                drawHeight = canvasHeight;
            }

            // =================================================
            // SMART
            // =================================================

            case SMART -> {

                boolean useCover =
                        imageHorizontal == canvasHorizontal;

                if (useCover) {

                    if (imageRatio > canvasRatio) {

                        drawHeight = canvasHeight;

                        drawWidth =
                                (int) Math.round(
                                        canvasHeight * imageRatio
                                );

                    } else {

                        drawWidth = canvasWidth;

                        drawHeight =
                                (int) Math.round(
                                        canvasWidth / imageRatio
                                );
                    }

                } else {

                    if (imageRatio > canvasRatio) {

                        drawWidth = canvasWidth;

                        drawHeight =
                                (int) Math.round(
                                        canvasWidth / imageRatio
                                );

                    } else {

                        drawHeight = canvasHeight;

                        drawWidth =
                                (int) Math.round(
                                        canvasHeight * imageRatio
                                );
                    }
                }
            }
        }

        // =====================================================
        // CENTER IMAGE
        // =====================================================

        int offsetX =
                (canvasWidth - drawWidth) / 2;

        int offsetY =
                (canvasHeight - drawHeight) / 2;

        // =====================================================
        // DRAW IMAGE
        // =====================================================

        g.drawImage(
                original,
                offsetX,
                offsetY,
                drawWidth,
                drawHeight,
                null
        );

        g.dispose();

        // =====================================================
        // SPLIT INTO MAPS
        // =====================================================

        // 🔥 FAST PATH 1x1: El canvas ES el único mapa,
        // evitamos copiar la imagen a un nuevo BufferedImage innecesario.
        if (cols == 1 && rows == 1) {
            parts.add(canvas);
            return parts;
        }

        for (int y = 0; y < rows; y++) {

            for (int x = 0; x < cols; x++) {

                BufferedImage part =
                        new BufferedImage(
                                128,
                                128,
                                BufferedImage.TYPE_INT_RGB
                        );

                Graphics2D pg =
                        part.createGraphics();

                pg.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC
                );

                pg.drawImage(
                        canvas,
                        0,
                        0,
                        128,
                        128,
                        x * 128,
                        y * 128,
                        (x * 128) + 128,
                        (y * 128) + 128,
                        null
                );

                pg.dispose();

                parts.add(part);
            }
        }

        return parts;
    }
}