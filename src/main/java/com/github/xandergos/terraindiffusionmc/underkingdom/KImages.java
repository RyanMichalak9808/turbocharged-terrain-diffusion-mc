package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

/** Debug images of a measured cavern: floor height (top left), ceiling height (top right), height of air (bottom). */
final class KImages {
    private KImages() {
    }

    static void model(KModel m, Path file) throws Exception {
        int c = m.half, px = 3;
        BufferedImage img = new BufferedImage(c * px * 2, c * px, BufferedImage.TYPE_INT_RGB);
        for (int j = 0; j < c; j++) {
            for (int i = 0; i < c; i++) {
                int k = j * c + i;
                int a, b;
                if (m.floor[k] == KModel.CLOSED) {
                    a = b = 0x202020;
                } else {
                    float fl = (m.floor[k] + 10) / 50f, ce = m.ceil[k] / 110f;
                    a = grey(fl);
                    b = grey(ce);
                }
                for (int y = 0; y < px; y++) for (int x = 0; x < px; x++) {
                    img.setRGB(i * px + x, j * px + y, a);
                    img.setRGB(c * px + i * px + x, j * px + y, b);
                }
            }
        }
        javax.imageio.ImageIO.write(img, "png", file.toFile());
    }

    static int grey(float v) {
        int g = (int) (255 * Math.max(0, Math.min(1, v)));
        return (g << 16) | (g << 8) | g;
    }
}
