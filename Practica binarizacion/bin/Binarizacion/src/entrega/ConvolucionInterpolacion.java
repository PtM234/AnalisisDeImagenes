package entrega;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.Random;

public class ConvolucionInterpolacion {

    public enum Borde { CEROS, REPLICAR }

    private static double leer(int[][] f, int y, int x, Borde borde) {
        int h = f.length, w = f[0].length;
        if (y >= 0 && y < h && x >= 0 && x < w) return f[y][x];
        if (borde == Borde.CEROS) return 0;
        return f[Math.max(0, Math.min(h - 1, y))][Math.max(0, Math.min(w - 1, x))];
    }

    public static double[][] convolucion(int[][] f, double[][] k, Borde borde) {
        int h = f.length, w = f[0].length;
        int a = k.length / 2, b = k[0].length / 2;
        double[][] g = new double[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                double suma = 0;
                for (int s = -a; s <= a; s++)
                    for (int t = -b; t <= b; t++)
                        suma += k[s + a][t + b] * leer(f, y - s, x - t, borde);
                g[y][x] = suma;
            }
        return g;
    }

    public static double[][] correlacion(int[][] f, double[][] k, Borde borde) {
        int h = f.length, w = f[0].length;
        int a = k.length / 2, b = k[0].length / 2;
        double[][] g = new double[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                double suma = 0;
                for (int s = -a; s <= a; s++)
                    for (int t = -b; t <= b; t++)
                        suma += k[s + a][t + b] * leer(f, y + s, x + t, borde);
                g[y][x] = suma;
            }
        return g;
    }

    public static double[][] kernelPromedio(int n) {
        double[][] k = new double[n][n];
        for (double[] fila : k) Arrays.fill(fila, 1.0 / (n * n));
        return k;
    }

    public static double[][] kernelGaussiano(double sigma) {
        int r = (int) Math.ceil(3 * sigma), n = 2 * r + 1;
        double[][] k = new double[n][n];
        double suma = 0;
        for (int s = -r; s <= r; s++)
            for (int t = -r; t <= r; t++) {
                k[s + r][t + r] = Math.exp(-(s * s + t * t) / (2 * sigma * sigma));
                suma += k[s + r][t + r];
            }
        for (double[] fila : k)
            for (int j = 0; j < n; j++) fila[j] /= suma;
        return k;
    }

    public static final double[][] LAPLACIANO = {
            {1, 1, 1},
            {1, -8, 1},
            {1, 1, 1}
    };

    public static final double[][] SOBEL_X = {
            {-1, -2, -1},
            {0, 0, 0},
            {1, 2, 1}
    };

    public static final double[][] SOBEL_Y = {
            {-1, 0, 1},
            {-2, 0, 2},
            {-1, 0, 1}
    };

    public static final double[][] ASIMETRICO = {
            {0, 0, 0},
            {0, 0, 1},
            {0, 0, 0}
    };

    public static int[][] aEnteros(double[][] g) {
        int h = g.length, w = g[0].length;
        int[][] r = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                r[y][x] = ImagenUtil.clamp(g[y][x]);
        return r;
    }

    public static int[][] escalarAbsoluto(double[][] g) {
        double max = 1e-9;
        for (double[] fila : g) for (double v : fila) max = Math.max(max, Math.abs(v));
        int h = g.length, w = g[0].length;
        int[][] r = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                r[y][x] = ImagenUtil.clamp(255 * Math.abs(g[y][x]) / max);
        return r;
    }

    public static int[][] realceLaplaciano(int[][] f) {
        double[][] lap = convolucion(f, LAPLACIANO, Borde.REPLICAR);
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = ImagenUtil.clamp(f[y][x] - lap[y][x]);
        return g;
    }

    public static int[][] altoRealce(int[][] f, double sigma, double k) {
        double[][] suave = convolucion(f, kernelGaussiano(sigma), Borde.REPLICAR);
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = ImagenUtil.clamp(f[y][x] + k * (f[y][x] - suave[y][x]));
        return g;
    }

    public static double[][] gradienteSobel(int[][] f) {
        double[][] gx = convolucion(f, SOBEL_X, Borde.REPLICAR);
        double[][] gy = convolucion(f, SOBEL_Y, Borde.REPLICAR);
        int h = f.length, w = f[0].length;
        double[][] m = new double[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                m[y][x] = Math.abs(gx[y][x]) + Math.abs(gy[y][x]);
        return m;
    }

    public static int[][] mediana(int[][] f, int n) {
        int h = f.length, w = f[0].length, r = n / 2;
        int[][] g = new int[h][w];
        int[] ventana = new int[n * n];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int i = 0;
                for (int s = -r; s <= r; s++)
                    for (int t = -r; t <= r; t++)
                        ventana[i++] = (int) leer(f, y + s, x + t, Borde.REPLICAR);
                Arrays.sort(ventana);
                g[y][x] = ventana[ventana.length / 2];
            }
        return g;
    }

    public static int[][] salPimienta(int[][] f, double prob, long semilla) {
        Random rnd = new Random(semilla);
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                double u = rnd.nextDouble();
                if (u < prob / 2) g[y][x] = 0;
                else if (u < prob) g[y][x] = 255;
                else g[y][x] = f[y][x];
            }
        return g;
    }

    private static double origen(int destino, double factor) {
        return (destino + 0.5) / factor - 0.5;
    }

    public static int[][] vecinoMasCercano(int[][] f, double factor) {
        int h = f.length, w = f[0].length;
        int nh = (int) Math.round(h * factor), nw = (int) Math.round(w * factor);
        int[][] g = new int[nh][nw];
        for (int y = 0; y < nh; y++)
            for (int x = 0; x < nw; x++) {
                int sy = (int) Math.round(origen(y, factor));
                int sx = (int) Math.round(origen(x, factor));
                g[y][x] = (int) leer(f, sy, sx, Borde.REPLICAR);
            }
        return g;
    }

    public static int[][] bilineal(int[][] f, double factor) {
        int h = f.length, w = f[0].length;
        int nh = (int) Math.round(h * factor), nw = (int) Math.round(w * factor);
        int[][] g = new int[nh][nw];
        for (int y = 0; y < nh; y++) {
            double sy = origen(y, factor);
            int y0 = (int) Math.floor(sy);
            double dy = sy - y0;
            for (int x = 0; x < nw; x++) {
                double sx = origen(x, factor);
                int x0 = (int) Math.floor(sx);
                double dx = sx - x0;
                double a = leer(f, y0, x0, Borde.REPLICAR);
                double b = leer(f, y0, x0 + 1, Borde.REPLICAR);
                double c = leer(f, y0 + 1, x0, Borde.REPLICAR);
                double d = leer(f, y0 + 1, x0 + 1, Borde.REPLICAR);
                double arriba = a + (b - a) * dx;
                double abajo = c + (d - c) * dx;
                g[y][x] = ImagenUtil.clamp(arriba + (abajo - arriba) * dy);
            }
        }
        return g;
    }

    private static double pesoCubico(double t) {
        double a = -0.5;
        t = Math.abs(t);
        if (t <= 1) return (a + 2) * t * t * t - (a + 3) * t * t + 1;
        if (t < 2) return a * t * t * t - 5 * a * t * t + 8 * a * t - 4 * a;
        return 0;
    }

    public static int[][] bicubica(int[][] f, double factor) {
        int h = f.length, w = f[0].length;
        int nh = (int) Math.round(h * factor), nw = (int) Math.round(w * factor);
        int[][] g = new int[nh][nw];
        for (int y = 0; y < nh; y++) {
            double sy = origen(y, factor);
            int y0 = (int) Math.floor(sy);
            for (int x = 0; x < nw; x++) {
                double sx = origen(x, factor);
                int x0 = (int) Math.floor(sx);
                double suma = 0;
                for (int m = -1; m <= 2; m++) {
                    double wy = pesoCubico(sy - (y0 + m));
                    for (int n = -1; n <= 2; n++) {
                        double wx = pesoCubico(sx - (x0 + n));
                        suma += wy * wx * leer(f, y0 + m, x0 + n, Borde.REPLICAR);
                    }
                }
                g[y][x] = ImagenUtil.clamp(suma);
            }
        }
        return g;
    }

    public static double errorCuadraticoMedio(int[][] a, int[][] b) {
        int h = Math.min(a.length, b.length), w = Math.min(a[0].length, b[0].length);
        double suma = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                double d = a[y][x] - b[y][x];
                suma += d * d;
            }
        return suma / (h * w);
    }

    private static String centro(double[][] g) {
        StringBuilder sb = new StringBuilder();
        for (int y = 1; y <= 3; y++) {
            sb.append("[");
            for (int x = 1; x <= 3; x++) sb.append((int) g[y][x]).append(x < 3 ? " " : "");
            sb.append("]");
        }
        return sb.toString();
    }

    private static int[][] recortar(int[][] f, int y0, int x0, int alto, int ancho) {
        int[][] g = new int[alto][ancho];
        for (int y = 0; y < alto; y++)
            for (int x = 0; x < ancho; x++)
                g[y][x] = (int) leer(f, y0 + y, x0 + x, Borde.REPLICAR);
        return g;
    }

    private static void guardarYMostrar(String ventana, String carpeta, String[] titulos, int[][][] ms)
            throws IOException {
        BufferedImage[] imgs = new BufferedImage[ms.length];
        for (int i = 0; i < ms.length; i++) {
            imgs[i] = ImagenUtil.desdeMatrizGris(ms[i]);
            String nombre = titulos[i].toLowerCase().replaceAll("[^a-z0-9]+", "_");
            ImagenUtil.guardar(imgs[i], "salida/" + carpeta + "/" + i + "_" + nombre + ".png");
        }
        ImagenUtil.mostrar(ventana, titulos, imgs);
    }

    public static void main(String[] args) throws IOException {
        BufferedImage img = ImagenUtil.cargarDesdeArgsODialogo(args);
        int[][] f = ImagenUtil.aMatrizGris(img);

        int[][] impulso = new int[5][5];
        impulso[2][2] = 1;
        double[][] k123 = {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}};
        System.out.println("Respuesta al impulso (centro 3x3):");
        System.out.println("  correlacion -> " + centro(correlacion(impulso, k123, Borde.CEROS)) + "  (kernel rotado 180)");
        System.out.println("  convolucion -> " + centro(convolucion(impulso, k123, Borde.CEROS)) + "  (kernel tal cual)");

        int[][] ruidosa = salPimienta(f, 0.08, 7);
        int[][] ruidoPromedio = aEnteros(convolucion(ruidosa, kernelPromedio(3), Borde.REPLICAR));
        int[][] ruidoMediana = mediana(ruidosa, 3);
        System.out.printf("ECM sal y pimienta: ruidosa=%.1f  promedio3x3=%.1f  mediana3x3=%.1f%n",
                errorCuadraticoMedio(f, ruidosa),
                errorCuadraticoMedio(f, ruidoPromedio),
                errorCuadraticoMedio(f, ruidoMediana));

        String[] titulosConv = {
                "Original",
                "Promedio 5x5 (bordes en ceros)",
                "Promedio 5x5 (bordes replicados)",
                "Gaussiano sigma=2",
                "Laplaciano |.|",
                "Realce f - Laplaciano",
                "Alto realce k=1.5",
                "Gradiente Sobel",
                "Sal y pimienta 8%",
                "Promedio 3x3 sobre ruido",
                "Mediana 3x3 sobre ruido"
        };
        int[][][] conv2 = {
                f,
                aEnteros(convolucion(f, kernelPromedio(5), Borde.CEROS)),
                aEnteros(convolucion(f, kernelPromedio(5), Borde.REPLICAR)),
                aEnteros(convolucion(f, kernelGaussiano(2), Borde.REPLICAR)),
                escalarAbsoluto(convolucion(f, LAPLACIANO, Borde.REPLICAR)),
                realceLaplaciano(f),
                altoRealce(f, 2, 1.5),
                escalarAbsoluto(gradienteSobel(f)),
                ruidosa,
                ruidoPromedio,
                ruidoMediana
        };
        guardarYMostrar("Convolucion", "convolucion", titulosConv, conv2);

        int factor = 4;
        int[][] chica = bilineal(aEnteros(convolucion(f, kernelGaussiano(factor / 2.0), Borde.REPLICAR)), 1.0 / factor);
        int[][] nn = vecinoMasCercano(chica, factor);
        int[][] bl = bilineal(chica, factor);
        int[][] bc = bicubica(chica, factor);
        System.out.printf("Reduccion x1/%d y ampliacion x%d, ECM contra original: vecino=%.1f  bilineal=%.1f  bicubica=%.1f%n",
                factor, factor,
                errorCuadraticoMedio(f, nn), errorCuadraticoMedio(f, bl), errorCuadraticoMedio(f, bc));

        int ch = Math.max(8, chica.length / 3), cw = Math.max(8, chica[0].length / 3);
        int cy = chica.length / 2 - ch / 2, cx = chica[0].length / 2 - cw / 2;
        int[][] recorte = recortar(chica, cy, cx, ch, cw);
        int zoom = 8;

        String[] titulosInterp = {
                "Original",
                "Reducida x1/" + factor,
                "Ampliada x" + factor + " vecino mas cercano",
                "Ampliada x" + factor + " bilineal",
                "Ampliada x" + factor + " bicubica",
                "Zoom x" + zoom + " vecino",
                "Zoom x" + zoom + " bilineal",
                "Zoom x" + zoom + " bicubica"
        };
        int[][][] interp = {
                f, chica, nn, bl, bc,
                vecinoMasCercano(recorte, zoom),
                bilineal(recorte, zoom),
                bicubica(recorte, zoom)
        };
        guardarYMostrar("Interpolacion", "interpolacion", titulosInterp, interp);

        System.out.println("Resultados guardados en salida/convolucion/ y salida/interpolacion/");
    }
}
