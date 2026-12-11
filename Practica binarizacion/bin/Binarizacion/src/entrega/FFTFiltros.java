package entrega;

import java.awt.image.BufferedImage;
import java.io.IOException;

public class FFTFiltros {

    public enum Tipo { IDEAL, BUTTERWORTH, GAUSSIANO }

    public static void fft(double[] re, double[] im, boolean inversa) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int largo = 2; largo <= n; largo <<= 1) {
            double ang = 2 * Math.PI / largo * (inversa ? 1 : -1);
            double wRe = Math.cos(ang), wIm = Math.sin(ang);
            for (int i = 0; i < n; i += largo) {
                double uRe = 1, uIm = 0;
                for (int k = 0; k < largo / 2; k++) {
                    int a = i + k, b = i + k + largo / 2;
                    double vRe = re[b] * uRe - im[b] * uIm;
                    double vIm = re[b] * uIm + im[b] * uRe;
                    re[b] = re[a] - vRe; im[b] = im[a] - vIm;
                    re[a] += vRe; im[a] += vIm;
                    double t = uRe * wRe - uIm * wIm;
                    uIm = uRe * wIm + uIm * wRe;
                    uRe = t;
                }
            }
        }
        if (inversa) {
            for (int i = 0; i < n; i++) { re[i] /= n; im[i] /= n; }
        }
    }

    public static void fft2D(double[][] re, double[][] im, boolean inversa) {
        int p = re.length, q = re[0].length;
        for (int u = 0; u < p; u++) fft(re[u], im[u], inversa);
        double[] cRe = new double[p], cIm = new double[p];
        for (int v = 0; v < q; v++) {
            for (int u = 0; u < p; u++) { cRe[u] = re[u][v]; cIm[u] = im[u][v]; }
            fft(cRe, cIm, inversa);
            for (int u = 0; u < p; u++) { re[u][v] = cRe[u]; im[u][v] = cIm[u]; }
        }
    }

    public static int potenciaDeDos(int n) {
        int p = 1;
        while (p < n) p <<= 1;
        return p;
    }

    public static class Espectro {
        public final double[][] re, im;
        public final int m, n;

        Espectro(double[][] re, double[][] im, int m, int n) {
            this.re = re; this.im = im; this.m = m; this.n = n;
        }

        public int p() { return re.length; }
        public int q() { return re[0].length; }
    }

    public static Espectro transformar(int[][] f) {
        int m = f.length, n = f[0].length;
        int p = potenciaDeDos(2 * m), q = potenciaDeDos(2 * n);
        double[][] re = new double[p][q], im = new double[p][q];
        for (int x = 0; x < m; x++)
            for (int y = 0; y < n; y++)
                re[x][y] = f[x][y] * (((x + y) & 1) == 0 ? 1 : -1);
        fft2D(re, im, false);
        return new Espectro(re, im, m, n);
    }

    public static double[][] antitransformar(Espectro e, double[][] h) {
        int p = e.p(), q = e.q();
        double[][] re = new double[p][q], im = new double[p][q];
        for (int u = 0; u < p; u++)
            for (int v = 0; v < q; v++) {
                re[u][v] = e.re[u][v] * h[u][v];
                im[u][v] = e.im[u][v] * h[u][v];
            }
        fft2D(re, im, true);
        double[][] g = new double[e.m][e.n];
        for (int x = 0; x < e.m; x++)
            for (int y = 0; y < e.n; y++)
                g[x][y] = re[x][y] * (((x + y) & 1) == 0 ? 1 : -1);
        return g;
    }

    public static double distancia(int u, int v, int p, int q) {
        double du = u - p / 2.0, dv = v - q / 2.0;
        return Math.sqrt(du * du + dv * dv);
    }

    public static double[][] pasaBajas(Tipo tipo, int p, int q, double d0, int orden) {
        double[][] h = new double[p][q];
        for (int u = 0; u < p; u++)
            for (int v = 0; v < q; v++) {
                double d = distancia(u, v, p, q);
                switch (tipo) {
                    case IDEAL:
                        h[u][v] = d <= d0 ? 1 : 0;
                        break;
                    case BUTTERWORTH:
                        h[u][v] = 1.0 / (1 + Math.pow(d / d0, 2 * orden));
                        break;
                    default:
                        h[u][v] = Math.exp(-(d * d) / (2 * d0 * d0));
                }
            }
        return h;
    }

    public static double[][] pasaAltas(Tipo tipo, int p, int q, double d0, int orden) {
        double[][] h = pasaBajas(tipo, p, q, d0, orden);
        for (double[] fila : h)
            for (int v = 0; v < fila.length; v++) fila[v] = 1 - fila[v];
        return h;
    }

    public static double[][] espectroMagnitud(Espectro e) {
        double[][] s = new double[e.p()][e.q()];
        for (int u = 0; u < e.p(); u++)
            for (int v = 0; v < e.q(); v++)
                s[u][v] = Math.hypot(e.re[u][v], e.im[u][v]);
        return s;
    }

    public static double[][] fase(Espectro e) {
        double[][] s = new double[e.p()][e.q()];
        for (int u = 0; u < e.p(); u++)
            for (int v = 0; v < e.q(); v++)
                s[u][v] = Math.atan2(e.im[u][v], e.re[u][v]);
        return s;
    }

    public static double porcentajePotencia(Espectro e, double d0) {
        double total = 0, dentro = 0;
        for (int u = 0; u < e.p(); u++)
            for (int v = 0; v < e.q(); v++) {
                double pot = e.re[u][v] * e.re[u][v] + e.im[u][v] * e.im[u][v];
                total += pot;
                if (distancia(u, v, e.p(), e.q()) <= d0) dentro += pot;
            }
        return 100 * dentro / total;
    }

    public static int[][] escalaLog(double[][] s) {
        double max = 0;
        for (double[] fila : s) for (double v : fila) max = Math.max(max, Math.log1p(Math.abs(v)));
        int[][] r = new int[s.length][s[0].length];
        for (int i = 0; i < s.length; i++)
            for (int j = 0; j < s[0].length; j++)
                r[i][j] = ImagenUtil.clamp(255 * Math.log1p(Math.abs(s[i][j])) / max);
        return r;
    }

    public static int[][] escalaLineal(double[][] s) {
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (double[] fila : s) for (double v : fila) { min = Math.min(min, v); max = Math.max(max, v); }
        double rango = max - min == 0 ? 1 : max - min;
        int[][] r = new int[s.length][s[0].length];
        for (int i = 0; i < s.length; i++)
            for (int j = 0; j < s[0].length; j++)
                r[i][j] = ImagenUtil.clamp(255 * (s[i][j] - min) / rango);
        return r;
    }

    public static int[][] recortarRango(double[][] g) {
        int[][] r = new int[g.length][g[0].length];
        for (int i = 0; i < g.length; i++)
            for (int j = 0; j < g[0].length; j++)
                r[i][j] = ImagenUtil.clamp(g[i][j]);
        return r;
    }

    private static double errorMaximo(int[][] f, double[][] g) {
        double e = 0;
        for (int i = 0; i < f.length; i++)
            for (int j = 0; j < f[0].length; j++)
                e = Math.max(e, Math.abs(f[i][j] - g[i][j]));
        return e;
    }

    public static void main(String[] args) throws IOException {
        BufferedImage img = ImagenUtil.cargarDesdeArgsODialogo(args);
        int[][] f = ImagenUtil.aMatrizGris(img);
        int orden = 2;

        long t0 = System.currentTimeMillis();
        Espectro e = transformar(f);
        long t1 = System.currentTimeMillis();
        int p = e.p(), q = e.q();
        double d0 = args.length > 1 ? Double.parseDouble(args[1]) : Math.min(p, q) * 0.05;

        System.out.printf("Imagen %dx%d, rellenada a %dx%d, FFT en %d ms%n", f.length, f[0].length, p, q, t1 - t0);
        System.out.printf("F(0,0)/MN = %.2f (debe ser la media de la imagen)%n",
                Math.hypot(e.re[p / 2][q / 2], e.im[p / 2][q / 2]) / (f.length * (double) f[0].length));
        System.out.printf("Error maximo de ida y vuelta (sin filtro): %.2e%n",
                errorMaximo(f, antitransformar(e, pasaBajas(Tipo.IDEAL, p, q, Double.MAX_VALUE, 1))));
        System.out.printf("D0 = %.1f -> %.2f%% de la potencia queda dentro del circulo%n", d0, porcentajePotencia(e, d0));

        Tipo[] tipos = Tipo.values();
        String[] nombreTipo = {"ideal", "Butterworth n=" + orden, "gaussiano"};

        int total = 3 + tipos.length * 4;
        String[] titulos = new String[total];
        int[][][] ms = new int[total][][];
        titulos[0] = "Original";
        ms[0] = f;
        titulos[1] = "Espectro |F| (log)";
        ms[1] = escalaLog(espectroMagnitud(e));
        titulos[2] = "Fase";
        ms[2] = escalaLineal(fase(e));

        int i = 3;
        for (int t = 0; t < tipos.length; t++) {
            double[][] hBajas = pasaBajas(tipos[t], p, q, d0, orden);
            double[][] hAltas = pasaAltas(tipos[t], p, q, d0, orden);
            titulos[i] = "H pasa bajas " + nombreTipo[t];
            ms[i++] = escalaLineal(hBajas);
            titulos[i] = "Pasa bajas " + nombreTipo[t];
            ms[i++] = recortarRango(antitransformar(e, hBajas));
            titulos[i] = "H pasa altas " + nombreTipo[t];
            ms[i++] = escalaLineal(hAltas);
            titulos[i] = "Pasa altas " + nombreTipo[t];
            ms[i++] = escalaLineal(antitransformar(e, hAltas));
        }

        BufferedImage[] imgs = new BufferedImage[total];
        for (int k = 0; k < total; k++) {
            imgs[k] = ImagenUtil.desdeMatrizGris(ms[k]);
            String nombre = titulos[k].toLowerCase().replaceAll("[^a-z0-9]+", "_");
            ImagenUtil.guardar(imgs[k], "salida/fft/" + k + "_" + nombre + ".png");
        }
        System.out.println("Resultados guardados en salida/fft/");

        ImagenUtil.mostrar("FFT y filtros (D0=" + String.format("%.1f", d0) + ")", titulos, imgs);
    }
}
