package entrega;

import java.awt.image.BufferedImage;
import java.io.IOException;

public class Histograma {

    public static final int L = 256;

    public static double[] normalizado(int[] h) {
        long n = 0;
        for (int v : h) n += v;
        double[] p = new double[L];
        for (int k = 0; k < L; k++) p[k] = (double) h[k] / n;
        return p;
    }

    public static double media(double[] p) {
        double m = 0;
        for (int k = 0; k < L; k++) m += k * p[k];
        return m;
    }

    public static double varianza(double[] p) {
        double m = media(p), v = 0;
        for (int k = 0; k < L; k++) v += (k - m) * (k - m) * p[k];
        return v;
    }

    public static int[][] aplicar(int[][] f, int[] t) {
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = t[f[y][x]];
        return g;
    }

    public static int[] transformacionEstiramiento(int[] h) {
        int rMin = 0, rMax = L - 1;
        while (rMin < L - 1 && h[rMin] == 0) rMin++;
        while (rMax > 0 && h[rMax] == 0) rMax--;
        int[] t = new int[L];
        for (int r = 0; r < L; r++) {
            if (rMax == rMin) t[r] = r;
            else t[r] = ImagenUtil.clamp((double) (r - rMin) * (L - 1) / (rMax - rMin));
        }
        return t;
    }

    public static int[] transformacionEcualizacion(int[] h) {
        double[] p = normalizado(h);
        int[] t = new int[L];
        double acumulada = 0;
        for (int k = 0; k < L; k++) {
            acumulada += p[k];
            t[k] = ImagenUtil.clamp((L - 1) * acumulada);
        }
        return t;
    }

    public static double[] histogramaGaussiano(double media, double sigma) {
        double[] pz = new double[L];
        double suma = 0;
        for (int z = 0; z < L; z++) {
            pz[z] = Math.exp(-0.5 * Math.pow((z - media) / sigma, 2));
            suma += pz[z];
        }
        for (int z = 0; z < L; z++) pz[z] /= suma;
        return pz;
    }

    public static int[] transformacionEspecificacion(int[] h, double[] pz) {
        int[] s = transformacionEcualizacion(h);
        int[] g = new int[L];
        double acumulada = 0;
        for (int q = 0; q < L; q++) {
            acumulada += pz[q];
            g[q] = ImagenUtil.clamp((L - 1) * acumulada);
        }
        int[] t = new int[L];
        for (int k = 0; k < L; k++) {
            int mejor = 0, menorDif = Integer.MAX_VALUE;
            for (int q = 0; q < L; q++) {
                int dif = Math.abs(g[q] - s[k]);
                if (dif < menorDif) {
                    menorDif = dif;
                    mejor = q;
                }
            }
            t[k] = mejor;
        }
        return t;
    }

    public static int[][] ecualizacionLocal(int[][] f, int radio) {
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - radio), y1 = Math.min(h - 1, y + radio);
            int[] hist = new int[L];
            int n = 0;
            for (int yy = y0; yy <= y1; yy++)
                for (int xx = 0; xx <= Math.min(w - 1, radio); xx++) {
                    hist[f[yy][xx]]++;
                    n++;
                }
            for (int x = 0; x < w; x++) {
                if (x > 0) {
                    int sale = x - radio - 1, entra = x + radio;
                    for (int yy = y0; yy <= y1; yy++) {
                        if (sale >= 0) {
                            hist[f[yy][sale]]--;
                            n--;
                        }
                        if (entra < w) {
                            hist[f[yy][entra]]++;
                            n++;
                        }
                    }
                }
                int v = f[y][x], menores = 0;
                for (int k = 0; k <= v; k++) menores += hist[k];
                g[y][x] = ImagenUtil.clamp((L - 1) * (double) menores / n);
            }
        }
        return g;
    }

    public static int[][] realceEstadisticoLocal(int[][] f, int radio, double e,
                                                 double k0, double k1, double k2) {
        int h = f.length, w = f[0].length;
        long[][] s = new long[h + 1][w + 1];
        long[][] s2 = new long[h + 1][w + 1];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                long v = f[y][x];
                s[y + 1][x + 1] = v + s[y][x + 1] + s[y + 1][x] - s[y][x];
                s2[y + 1][x + 1] = v * v + s2[y][x + 1] + s2[y + 1][x] - s2[y][x];
            }

        double[] p = normalizado(ImagenUtil.histograma(f));
        double mG = media(p), sigmaG = Math.sqrt(varianza(p));

        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - radio), y1 = Math.min(h - 1, y + radio);
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - radio), x1 = Math.min(w - 1, x + radio);
                int area = (y1 - y0 + 1) * (x1 - x0 + 1);
                double suma = s[y1 + 1][x1 + 1] - s[y0][x1 + 1] - s[y1 + 1][x0] + s[y0][x0];
                double suma2 = s2[y1 + 1][x1 + 1] - s2[y0][x1 + 1] - s2[y1 + 1][x0] + s2[y0][x0];
                double mS = suma / area;
                double sigmaS = Math.sqrt(Math.max(0, suma2 / area - mS * mS));
                boolean oscuro = mS <= k0 * mG;
                boolean contrasteBajo = sigmaS >= k1 * sigmaG && sigmaS <= k2 * sigmaG;
                g[y][x] = (oscuro && contrasteBajo) ? ImagenUtil.clamp(e * f[y][x]) : f[y][x];
            }
        }
        return g;
    }

    private static void imprimirEstadisticas(String nombre, int[][] m) {
        int[] h = ImagenUtil.histograma(m);
        double[] p = normalizado(h);
        int min = 0, max = L - 1;
        while (h[min] == 0) min++;
        while (h[max] == 0) max--;
        System.out.printf("%-22s media=%7.2f  desv=%6.2f  min=%3d  max=%3d%n",
                nombre, media(p), Math.sqrt(varianza(p)), min, max);
    }

    public static void main(String[] args) throws IOException {
        BufferedImage img = ImagenUtil.cargarDesdeArgsODialogo(args);
        int[][] f = ImagenUtil.aMatrizGris(img);
        int[] h = ImagenUtil.histograma(f);

        double[] pz;
        String nombreObjetivo;
        if (args.length > 1) {
            pz = normalizado(ImagenUtil.histograma(ImagenUtil.aMatrizGris(ImagenUtil.cargar(args[1]))));
            nombreObjetivo = "Especificado (imagen ref.)";
        } else {
            pz = histogramaGaussiano(128, 40);
            nombreObjetivo = "Especificado (gauss 128,40)";
        }

        int radio = Math.max(3, Math.min(f.length, f[0].length) / 20);

        String[] nombres = {
                "Original",
                "Estiramiento",
                "Ecualizado",
                nombreObjetivo,
                "Ecualizacion local r=" + radio,
                "Realce estadistico local"
        };
        int[][][] resultados = {
                f,
                aplicar(f, transformacionEstiramiento(h)),
                aplicar(f, transformacionEcualizacion(h)),
                aplicar(f, transformacionEspecificacion(h, pz)),
                ecualizacionLocal(f, radio),
                realceEstadisticoLocal(f, 1, 4.0, 0.4, 0.02, 0.4)
        };

        String[] titulos = new String[nombres.length * 2];
        BufferedImage[] imgs = new BufferedImage[nombres.length * 2];
        for (int i = 0; i < nombres.length; i++) {
            imprimirEstadisticas(nombres[i], resultados[i]);
            titulos[2 * i] = nombres[i];
            titulos[2 * i + 1] = "Histograma: " + nombres[i];
            imgs[2 * i] = ImagenUtil.desdeMatrizGris(resultados[i]);
            imgs[2 * i + 1] = ImagenUtil.dibujarHistograma(ImagenUtil.histograma(resultados[i]));
        }

        for (int i = 0; i < imgs.length; i++) {
            String nombre = titulos[i].toLowerCase().replaceAll("[^a-z0-9]+", "_");
            ImagenUtil.guardar(imgs[i], "salida/histograma/" + i + "_" + nombre + ".png");
        }
        System.out.println("Resultados guardados en salida/histograma/");

        ImagenUtil.mostrar("Histograma", titulos, imgs);
    }
}
