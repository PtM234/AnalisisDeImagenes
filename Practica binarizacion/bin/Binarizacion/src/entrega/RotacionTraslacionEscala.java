package entrega;

import java.awt.image.BufferedImage;
import java.io.IOException;

public class RotacionTraslacionEscala {

    public static double[][] matrizTraslacion(double tx, double ty) {
        return new double[][]{{1, 0, tx}, {0, 1, ty}, {0, 0, 1}};
    }

    public static double[][] matrizEscala(double sx, double sy) {
        return new double[][]{{sx, 0, 0}, {0, sy, 0}, {0, 0, 1}};
    }

    public static double[][] matrizRotacion(double grados) {
        double t = Math.toRadians(grados), c = Math.cos(t), s = Math.sin(t);
        return new double[][]{{c, -s, 0}, {s, c, 0}, {0, 0, 1}};
    }

    public static double[][] multiplicar(double[][] a, double[][] b) {
        double[][] r = new double[3][3];
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                for (int k = 0; k < 3; k++)
                    r[i][j] += a[i][k] * b[k][j];
        return r;
    }

    public static double[][] inversa(double[][] m) {
        double a = m[0][0], b = m[0][1], c = m[0][2];
        double d = m[1][0], e = m[1][1], f = m[1][2];
        double det = a * e - b * d;
        return new double[][]{
                {e / det, -b / det, (b * f - c * e) / det},
                {-d / det, a / det, (c * d - a * f) / det},
                {0, 0, 1}
        };
    }

    public static double[][] alrededorDelCentro(double[][] t, double cx, double cy) {
        return multiplicar(matrizTraslacion(cx, cy), multiplicar(t, matrizTraslacion(-cx, -cy)));
    }

    private static double muestraBilineal(int[][] f, double x, double y) {
        int h = f.length, w = f[0].length;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        if (x0 < -1 || y0 < -1 || x0 >= w || y0 >= h) return 0;
        double dx = x - x0, dy = y - y0;
        double a = valor(f, y0, x0), b = valor(f, y0, x0 + 1);
        double c = valor(f, y0 + 1, x0), d = valor(f, y0 + 1, x0 + 1);
        double arriba = a + (b - a) * dx, abajo = c + (d - c) * dx;
        return arriba + (abajo - arriba) * dy;
    }

    private static double valor(int[][] f, int y, int x) {
        if (y < 0 || y >= f.length || x < 0 || x >= f[0].length) return 0;
        return f[y][x];
    }

    public static int[][] transformar(int[][] f, double[][] t) {
        int h = f.length, w = f[0].length;
        double[][] inv = inversa(t);
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                double sx = inv[0][0] * x + inv[0][1] * y + inv[0][2];
                double sy = inv[1][0] * x + inv[1][1] * y + inv[1][2];
                g[y][x] = ImagenUtil.clamp(muestraBilineal(f, sx, sy));
            }
        return g;
    }

    public static int[][] transformarMapeoDirecto(int[][] f, double[][] t) {
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int dx = (int) Math.round(t[0][0] * x + t[0][1] * y + t[0][2]);
                int dy = (int) Math.round(t[1][0] * x + t[1][1] * y + t[1][2]);
                if (dx >= 0 && dx < w && dy >= 0 && dy < h) g[dy][dx] = f[y][x];
            }
        return g;
    }

    public static int[][] espejo(int[][] f) {
        int h = f.length, w = f[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][w - 1 - x] = f[y][x];
        return g;
    }

    public static int[][] enLienzo(int[][] f, double margen) {
        int h = f.length, w = f[0].length;
        int lado = (int) Math.ceil(Math.hypot(h, w) * margen);
        int[][] g = new int[lado][lado];
        int oy = (lado - h) / 2, ox = (lado - w) / 2;
        for (int y = 0; y < h; y++)
            System.arraycopy(f[y], 0, g[y + oy], ox, w);
        return g;
    }

    public static double momento(int[][] f, int p, int q) {
        double m = 0;
        for (int y = 0; y < f.length; y++)
            for (int x = 0; x < f[0].length; x++)
                if (f[y][x] != 0) m += Math.pow(x, p) * Math.pow(y, q) * f[y][x];
        return m;
    }

    public static double[] centroide(int[][] f) {
        double m00 = momento(f, 0, 0);
        return new double[]{momento(f, 1, 0) / m00, momento(f, 0, 1) / m00};
    }

    public static double momentoCentral(int[][] f, int p, int q, double xc, double yc) {
        double mu = 0;
        for (int y = 0; y < f.length; y++)
            for (int x = 0; x < f[0].length; x++)
                if (f[y][x] != 0) mu += Math.pow(x - xc, p) * Math.pow(y - yc, q) * f[y][x];
        return mu;
    }

    public static double[][] momentosNormalizados(int[][] f) {
        double[] c = centroide(f);
        double mu00 = momentoCentral(f, 0, 0, c[0], c[1]);
        double[][] eta = new double[4][4];
        for (int p = 0; p <= 3; p++)
            for (int q = 0; p + q <= 3; q++) {
                if (p + q < 2) continue;
                double gamma = (p + q) / 2.0 + 1;
                eta[p][q] = momentoCentral(f, p, q, c[0], c[1]) / Math.pow(mu00, gamma);
            }
        return eta;
    }

    public static double[] hu(int[][] f) {
        double[][] n = momentosNormalizados(f);
        double n20 = n[2][0], n02 = n[0][2], n11 = n[1][1];
        double n30 = n[3][0], n03 = n[0][3], n21 = n[2][1], n12 = n[1][2];

        double a = n30 + n12, b = n21 + n03;
        double c = n30 - 3 * n12, d = 3 * n21 - n03;

        double[] phi = new double[7];
        phi[0] = n20 + n02;
        phi[1] = (n20 - n02) * (n20 - n02) + 4 * n11 * n11;
        phi[2] = c * c + d * d;
        phi[3] = a * a + b * b;
        phi[4] = c * a * (a * a - 3 * b * b) + d * b * (3 * a * a - b * b);
        phi[5] = (n20 - n02) * (a * a - b * b) + 4 * n11 * a * b;
        phi[6] = d * a * (a * a - 3 * b * b) - c * b * (3 * a * a - b * b);
        return phi;
    }

    public static double[] huLog(double[] phi) {
        double[] r = new double[phi.length];
        for (int i = 0; i < phi.length; i++)
            r[i] = phi[i] == 0 ? 0 : -Math.signum(phi[i]) * Math.log10(Math.abs(phi[i]));
        return r;
    }

    public static double orientacion(int[][] f) {
        double[] c = centroide(f);
        double mu11 = momentoCentral(f, 1, 1, c[0], c[1]);
        double mu20 = momentoCentral(f, 2, 0, c[0], c[1]);
        double mu02 = momentoCentral(f, 0, 2, c[0], c[1]);
        return Math.toDegrees(0.5 * Math.atan2(2 * mu11, mu20 - mu02));
    }

    public static void main(String[] args) throws IOException {
        BufferedImage img = ImagenUtil.cargarDesdeArgsODialogo(args);
        int[][] original = ImagenUtil.aMatrizGris(img);

        int maxLado = 256;
        double k = Math.min(1.0, (double) maxLado / Math.max(original.length, original[0].length));
        if (k < 1) original = transformarRecorte(original, k);

        int[][] f = enLienzo(original, 1.15);
        double c = f.length / 2.0;
        int lado = f.length;

        String[] nombres = {
                "Original",
                "Trasladada",
                "Escala 0.5",
                "Espejo",
                "Rotada 45",
                "Rotada 90",
                "Rot 30 + esc 0.7 + tras"
        };
        int[][][] versiones = {
                f,
                transformar(f, matrizTraslacion(lado * 0.08, -lado * 0.06)),
                transformar(f, alrededorDelCentro(matrizEscala(0.5, 0.5), c, c)),
                espejo(f),
                transformar(f, alrededorDelCentro(matrizRotacion(45), c, c)),
                transformar(f, alrededorDelCentro(matrizRotacion(90), c, c)),
                transformar(f, multiplicar(matrizTraslacion(-lado * 0.1, lado * 0.05),
                        alrededorDelCentro(multiplicar(matrizRotacion(30), matrizEscala(0.7, 0.7)), c, c)))
        };

        double[][] tabla = new double[versiones.length][];
        System.out.printf("%-26s", "Invariante");
        for (String n : nombres) System.out.printf("%14s", n.length() > 13 ? n.substring(0, 13) : n);
        System.out.println();
        for (int v = 0; v < versiones.length; v++) tabla[v] = huLog(hu(versiones[v]));
        for (int i = 0; i < 7; i++) {
            System.out.printf("%-26s", "phi" + (i + 1) + " (-sgn*log10|phi|)");
            for (double[] fila : tabla) System.out.printf("%14.4f", fila[i]);
            System.out.println();
        }

        System.out.printf("%-26s", "Centroide (x, y)");
        for (int[][] v : versiones) {
            double[] cc = centroide(v);
            System.out.printf("%14s", String.format("(%.0f,%.0f)", cc[0], cc[1]));
        }
        System.out.println();
        System.out.printf("%-26s", "Orientacion (grados)");
        for (int[][] v : versiones) System.out.printf("%14.1f", orientacion(v));
        System.out.println();

        int[][] directo = transformarMapeoDirecto(f, alrededorDelCentro(matrizRotacion(30), c, c));
        int[][] inverso = transformar(f, alrededorDelCentro(matrizRotacion(30), c, c));

        String[] titulos = new String[nombres.length + 2];
        BufferedImage[] imgs = new BufferedImage[nombres.length + 2];
        for (int v = 0; v < nombres.length; v++) {
            titulos[v] = nombres[v];
            imgs[v] = ImagenUtil.desdeMatrizGris(versiones[v]);
        }
        titulos[nombres.length] = "Rot 30 mapeo directo";
        imgs[nombres.length] = ImagenUtil.desdeMatrizGris(directo);
        titulos[nombres.length + 1] = "Rot 30 mapeo inverso";
        imgs[nombres.length + 1] = ImagenUtil.desdeMatrizGris(inverso);

        for (int i = 0; i < imgs.length; i++) {
            String nombre = titulos[i].toLowerCase().replaceAll("[^a-z0-9]+", "_");
            ImagenUtil.guardar(imgs[i], "salida/geometria/" + i + "_" + nombre + ".png");
        }
        System.out.println("Resultados guardados en salida/geometria/");

        ImagenUtil.mostrar("Rotacion, traslacion y escala - momentos de Hu", titulos, imgs);
    }

    private static int[][] transformarRecorte(int[][] f, double k) {
        int h = (int) Math.round(f.length * k), w = (int) Math.round(f[0].length * k);
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = ImagenUtil.clamp(muestraBilineal(f, (x + 0.5) / k - 0.5, (y + 0.5) / k - 0.5));
        return g;
    }
}
