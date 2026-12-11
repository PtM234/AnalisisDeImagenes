package entrega;

import java.awt.image.BufferedImage;
import java.io.IOException;

public class ManipulacionPixeles {
    public static BufferedImage canal(BufferedImage img, int canal) {
        BufferedImage out = nueva(img);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                int r = canal == 0 ? ImagenUtil.rojo(p) : 0;
                int g = canal == 1 ? ImagenUtil.verde(p) : 0;
                int b = canal == 2 ? ImagenUtil.azul(p) : 0;
                out.setRGB(x, y, ImagenUtil.empacar(r, g, b));
            }
        }
        return out;
    }

    public static BufferedImage grisPromedio(BufferedImage img) {
        BufferedImage out = nueva(img);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                int v = (ImagenUtil.rojo(p) + ImagenUtil.verde(p) + ImagenUtil.azul(p)) / 3;
                out.setRGB(x, y, ImagenUtil.empacar(v, v, v));
            }
        }
        return out;
    }

    public static BufferedImage grisLuminancia(BufferedImage img) {
        return ImagenUtil.desdeMatrizGris(ImagenUtil.aMatrizGris(img));
    }

    public static BufferedImage negativo(BufferedImage img) {
        BufferedImage out = nueva(img);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                out.setRGB(x, y, ImagenUtil.empacar(
                        255 - ImagenUtil.rojo(p),
                        255 - ImagenUtil.verde(p),
                        255 - ImagenUtil.azul(p)));
            }
        }
        return out;
    }

    public static BufferedImage brillo(BufferedImage img, int delta) {
        return aplicarLUT(img, construirLUT(r -> r + delta));
    }

    public static BufferedImage contraste(BufferedImage img, double factor) {
        return aplicarLUT(img, construirLUT(r -> factor * (r - 128) + 128));
    }

    public static BufferedImage gamma(BufferedImage img, double gamma) {
        return aplicarLUT(img, construirLUT(r -> 255.0 * Math.pow(r / 255.0, gamma)));
    }

    private static int[] construirLUT(java.util.function.DoubleUnaryOperator t) {
        int[] lut = new int[256];
        for (int r = 0; r < 256; r++) lut[r] = ImagenUtil.clamp(t.applyAsDouble(r));
        return lut;
    }

    private static BufferedImage aplicarLUT(BufferedImage img, int[] lut) {
        BufferedImage out = nueva(img);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                out.setRGB(x, y, ImagenUtil.empacar(
                        lut[ImagenUtil.rojo(p)],
                        lut[ImagenUtil.verde(p)],
                        lut[ImagenUtil.azul(p)]));
            }
        }
        return out;
    }

    private static BufferedImage nueva(BufferedImage img) {
        return new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
    }

    public static void main(String[] args) throws IOException {
        BufferedImage img = ImagenUtil.cargarDesdeArgsODialogo(args);

        int p = img.getRGB(0, 0);
        System.out.printf("Píxel (0,0): int=0x%06X  R=%d G=%d B=%d%n",
                p & 0xFFFFFF, ImagenUtil.rojo(p), ImagenUtil.verde(p), ImagenUtil.azul(p));
        System.out.printf("Tamaño: %d x %d = %d píxeles%n",
                img.getWidth(), img.getHeight(), img.getWidth() * img.getHeight());

        String[] titulos = {
                "Original", "Canal R", "Canal G", "Canal B",
                "Gris promedio", "Gris luminancia", "Negativo", "Brillo +60",
                "Brillo -60", "Contraste x1.8", "Contraste x0.5", "Gamma 0.5",
                "Gamma 2.0"
        };
        BufferedImage[] res = {
                img, canal(img, 0), canal(img, 1), canal(img, 2),
                grisPromedio(img), grisLuminancia(img), negativo(img), brillo(img, 60),
                brillo(img, -60), contraste(img, 1.8), contraste(img, 0.5), gamma(img, 0.5),
                gamma(img, 2.0)
        };

        for (int i = 0; i < res.length; i++) {
            String nombre = titulos[i].toLowerCase()
                    .replace("+", "mas").replace("-", "menos")
                    .replaceAll("[^a-z0-9]+", "_");
            ImagenUtil.guardar(res[i], "salida/pixeles/" + i + "_" + nombre + ".png");
        }
        System.out.println("Resultados guardados en salida/pixeles/");

        ImagenUtil.mostrar("Manipulación de píxeles", titulos, res);
    }
}
