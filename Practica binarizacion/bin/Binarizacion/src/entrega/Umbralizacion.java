package entrega;

import java.awt.image.BufferedImage;
import java.io.IOException;

public class Umbralizacion {
    public static int[][] umbralFijo(int[][] f, int t) {
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = f[y][x] > t ? 255 : 0;
        return g;
    }

    public static int[][] umbralInverso(int[][] f, int t) {
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = f[y][x] > t ? 0 : 255;
        return g;
    }

    public static int[][] umbralBanda(int[][] f, int t1, int t2) {
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = (f[y][x] >= t1 && f[y][x] <= t2) ? 255 : 0;
        return g;
    }

    public static int umbralIterativo(int[] hist, double deltaT) {
        double t = media(hist, 0, 255);
        double anterior;
        int iter = 0;
        do {
            anterior = t;
            int ti = (int) t;
            double m2 = media(hist, 0, ti);
            double m1 = media(hist, ti + 1, 255);
            t = (m1 + m2) / 2.0;
            iter++;
        } while (Math.abs(t - anterior) >= deltaT && iter < 100);
        System.out.printf("Iterativo: T = %.2f en %d iteraciones%n", t, iter);
        return (int) Math.round(t);
    }

    private static double media(int[] hist, int desde, int hasta) {
        long suma = 0, n = 0;
        for (int k = desde; k <= hasta; k++) {
            suma += (long) k * hist[k];
            n += hist[k];
        }
        return n == 0 ? desde : (double) suma / n;
    }

    public static int umbralOtsu(int[] hist) {
        long n = 0;
        for (int v : hist) n += v;

        double mG = 0;
        for (int i = 0; i < 256; i++) mG += i * (double) hist[i] / n;

        double p1 = 0, m = 0, mejorVar = -1;
        int mejorT = 0;
        for (int k = 0; k < 256; k++) {
            double pk = (double) hist[k] / n;
            p1 += pk;
            m += k * pk;
            if (p1 <= 0 || p1 >= 1) continue;
            double num = mG * p1 - m;
            double varB = num * num / (p1 * (1 - p1));
            if (varB > mejorVar) {
                mejorVar = varB;
                mejorT = k;
            }
        }

        double varG = 0;
        for (int i = 0; i < 256; i++) varG += (i - mG) * (i - mG) * hist[i] / n;
        System.out.printf("Otsu: T = %d, separabilidad = %.3f%n",
                mejorT, varG > 0 ? mejorVar / varG : 0);
        return mejorT;
    }

    public static int[][] umbralAdaptativo(int[][] f, int radio, int c) {
        int h = f.length, w = f[0].length;
        long[][] s = new long[h + 1][w + 1];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                s[y + 1][x + 1] = f[y][x] + s[y][x + 1] + s[y + 1][x] - s[y][x];

        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - radio), y1 = Math.min(h - 1, y + radio);
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - radio), x1 = Math.min(w - 1, x + radio);
                long suma = s[y1 + 1][x1 + 1] - s[y0][x1 + 1] - s[y1 + 1][x0] + s[y0][x0];
                int area = (y1 - y0 + 1) * (x1 - x0 + 1);
                double t = (double) suma / area - c;
                g[y][x] = f[y][x] > t ? 255 : 0;
            }
        }
        return g;
    }

    public static void main(String[] args) throws IOException {
        BufferedImage img = ImagenUtil.cargarDesdeArgsODialogo(args);
        int tFijo = args.length > 1 ? Integer.parseInt(args[1]) : 128;

        int[][] gris = ImagenUtil.aMatrizGris(img);
        int[] hist = ImagenUtil.histograma(gris);

        int tIter = umbralIterativo(hist, 0.5);
        int tOtsu = umbralOtsu(hist);
        int radio = Math.max(7, Math.min(gris.length, gris[0].length) / 8);

        String[] titulos = {
                "Original (gris)",
                "Histograma (T fijo, iterativo, Otsu)",
                "Fijo T=" + tFijo,
                "Inverso T=" + tFijo,
                "Banda [" + (tOtsu - 40) + "," + (tOtsu + 40) + "]",
                "Iterativo T=" + tIter,
                "Otsu T=" + tOtsu,
                "Adaptativo r=" + radio + " c=10"
        };
        BufferedImage[] res = {
                ImagenUtil.desdeMatrizGris(gris),
                ImagenUtil.dibujarHistograma(hist, tFijo, tIter, tOtsu),
                ImagenUtil.desdeMatrizGris(umbralFijo(gris, tFijo)),
                ImagenUtil.desdeMatrizGris(umbralInverso(gris, tFijo)),
                ImagenUtil.desdeMatrizGris(umbralBanda(gris, tOtsu - 40, tOtsu + 40)),
                ImagenUtil.desdeMatrizGris(umbralFijo(gris, tIter)),
                ImagenUtil.desdeMatrizGris(umbralFijo(gris, tOtsu)),
                ImagenUtil.desdeMatrizGris(umbralAdaptativo(gris, radio, 10))
        };

        for (int i = 0; i < res.length; i++) {
            String nombre = titulos[i].toLowerCase().replaceAll("[^a-z0-9]+", "_");
            ImagenUtil.guardar(res[i], "salida/umbral/" + i + "_" + nombre + ".png");
        }
        System.out.println("Resultados guardados en salida/umbral/");

        ImagenUtil.mostrar("Umbralización", titulos, res);
    }
}
