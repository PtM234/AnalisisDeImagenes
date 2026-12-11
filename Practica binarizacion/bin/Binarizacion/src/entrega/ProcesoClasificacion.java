package entrega;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

public class ProcesoClasificacion {

    public static final String[] NOMBRES_CARACTERISTICAS = {
            "elongacion", "rectangularidad", "compacidad", "phi1", "phi2", "phi3", "phi4"
    };

    public static final int LADO_MAXIMO = 400;

    public static class Etapas {
        public int[][] gris, diferencia, suavizada, binaria, mascara;
        public double[] caracteristicas;
        public double[] centroide;
        public double angulo, largo, ancho;
    }

    public static class Muestra {
        public final String archivo, clase;
        public final double[] x;

        public Muestra(String archivo, String clase, double[] x) {
            this.archivo = archivo; this.clase = clase; this.x = x;
        }
    }

    public static int[][] reducir(int[][] f) {
        int h = f.length, w = f[0].length;
        double k = (double) LADO_MAXIMO / Math.max(h, w);
        if (k >= 1) return f;
        int[][] suave = ConvolucionInterpolacion.aEnteros(
                ConvolucionInterpolacion.convolucion(f, ConvolucionInterpolacion.kernelGaussiano(0.5 / k),
                        ConvolucionInterpolacion.Borde.REPLICAR));
        return ConvolucionInterpolacion.bilineal(suave, k);
    }

    public static int[][] binarizar(int[][] f) {
        int t = Umbralizacion.umbralOtsu(ImagenUtil.histograma(f));
        int[][] b = new int[f.length][f[0].length];
        for (int y = 0; y < f.length; y++)
            for (int x = 0; x < f[0].length; x++)
                b[y][x] = f[y][x] > t ? 1 : 0;
        if (fraccionEnBorde(b) > 0.5) {
            for (int[] fila : b)
                for (int x = 0; x < fila.length; x++) fila[x] = 1 - fila[x];
        }
        return b;
    }

    private static double fraccionEnBorde(int[][] b) {
        int h = b.length, w = b[0].length, unos = 0, total = 0;
        for (int x = 0; x < w; x++) { unos += b[0][x] + b[h - 1][x]; total += 2; }
        for (int y = 1; y < h - 1; y++) { unos += b[y][0] + b[y][w - 1]; total += 2; }
        return (double) unos / total;
    }

    public static int[][] erosion(int[][] b, int r) {
        int h = b.length, w = b[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int v = 1;
                for (int s = -r; s <= r && v == 1; s++)
                    for (int t = -r; t <= r; t++) {
                        int yy = y + s, xx = x + t;
                        if (yy < 0 || yy >= h || xx < 0 || xx >= w || b[yy][xx] == 0) { v = 0; break; }
                    }
                g[y][x] = v;
            }
        return g;
    }

    public static int[][] dilatacion(int[][] b, int r) {
        int h = b.length, w = b[0].length;
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int v = 0;
                for (int s = -r; s <= r && v == 0; s++)
                    for (int t = -r; t <= r; t++) {
                        int yy = y + s, xx = x + t;
                        if (yy >= 0 && yy < h && xx >= 0 && xx < w && b[yy][xx] == 1) { v = 1; break; }
                    }
                g[y][x] = v;
            }
        return g;
    }

    public static int[][] apertura(int[][] b, int r) { return dilatacion(erosion(b, r), r); }

    public static int[][] cerradura(int[][] b, int r) { return erosion(dilatacion(b, r), r); }

    public static int[][] componenteMayor(int[][] b) {
        int h = b.length, w = b[0].length;
        int[][] etiqueta = new int[h][w];
        int actual = 0, mejor = 0, mejorArea = 0;
        int[] cola = new int[h * w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if (b[y][x] == 0 || etiqueta[y][x] != 0) continue;
                actual++;
                int ini = 0, fin = 0, area = 0;
                cola[fin++] = y * w + x;
                etiqueta[y][x] = actual;
                while (ini < fin) {
                    int p = cola[ini++], py = p / w, px = p % w;
                    area++;
                    int[][] vecinos = {{py - 1, px}, {py + 1, px}, {py, px - 1}, {py, px + 1}};
                    for (int[] v : vecinos) {
                        if (v[0] < 0 || v[0] >= h || v[1] < 0 || v[1] >= w) continue;
                        if (b[v[0]][v[1]] == 1 && etiqueta[v[0]][v[1]] == 0) {
                            etiqueta[v[0]][v[1]] = actual;
                            cola[fin++] = v[0] * w + v[1];
                        }
                    }
                }
                if (area > mejorArea) { mejorArea = area; mejor = actual; }
            }
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = etiqueta[y][x] == mejor && mejor != 0 ? 1 : 0;
        return g;
    }

    public static int[][] rellenarHuecos(int[][] b) {
        int h = b.length, w = b[0].length;
        boolean[][] fondo = new boolean[h][w];
        ArrayDeque<int[]> pila = new ArrayDeque<>();
        for (int x = 0; x < w; x++) { pila.push(new int[]{0, x}); pila.push(new int[]{h - 1, x}); }
        for (int y = 0; y < h; y++) { pila.push(new int[]{y, 0}); pila.push(new int[]{y, w - 1}); }
        while (!pila.isEmpty()) {
            int[] p = pila.pop();
            int y = p[0], x = p[1];
            if (y < 0 || y >= h || x < 0 || x >= w || fondo[y][x] || b[y][x] == 1) continue;
            fondo[y][x] = true;
            pila.push(new int[]{y - 1, x}); pila.push(new int[]{y + 1, x});
            pila.push(new int[]{y, x - 1}); pila.push(new int[]{y, x + 1});
        }
        int[][] g = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                g[y][x] = fondo[y][x] ? 0 : 1;
        return g;
    }

    public static int perimetro(int[][] b) {
        int h = b.length, w = b[0].length, p = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if (b[y][x] == 0) continue;
                if (y == 0 || y == h - 1 || x == 0 || x == w - 1
                        || b[y - 1][x] == 0 || b[y + 1][x] == 0 || b[y][x - 1] == 0 || b[y][x + 1] == 0) p++;
            }
        return p;
    }

    public static int[][][] canales(BufferedImage img) {
        int h = img.getHeight(), w = img.getWidth();
        int[][][] c = new int[3][h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int p = img.getRGB(x, y);
                c[0][y][x] = ImagenUtil.rojo(p);
                c[1][y][x] = ImagenUtil.verde(p);
                c[2][y][x] = ImagenUtil.azul(p);
            }
        return c;
    }

    public static double[] ajustarFondo(int[][] f, double franja) {
        int h = f.length, w = f[0].length;
        int by = Math.max(2, (int) (h * franja)), bx = Math.max(2, (int) (w * franja));
        double[][] ata = new double[6][6];
        double[] atb = new double[6];
        for (int y = 0; y < h; y += 2)
            for (int x = 0; x < w; x += 2) {
                if (y >= by && y < h - by && x >= bx && x < w - bx) continue;
                double u = (double) x / w, v = (double) y / h;
                double[] a = {1, u, v, u * u, u * v, v * v};
                for (int i = 0; i < 6; i++) {
                    atb[i] += a[i] * f[y][x];
                    for (int j = 0; j < 6; j++) ata[i][j] += a[i] * a[j];
                }
            }
        return resolver(ata, atb);
    }

    private static double[] resolver(double[][] a, double[] b) {
        int n = b.length;
        for (int col = 0; col < n; col++) {
            int piv = col;
            for (int r = col + 1; r < n; r++) if (Math.abs(a[r][col]) > Math.abs(a[piv][col])) piv = r;
            double[] tf = a[col]; a[col] = a[piv]; a[piv] = tf;
            double tb = b[col]; b[col] = b[piv]; b[piv] = tb;
            for (int r = col + 1; r < n; r++) {
                double k = a[r][col] / a[col][col];
                for (int c = col; c < n; c++) a[r][c] -= k * a[col][c];
                b[r] -= k * b[col];
            }
        }
        double[] x = new double[n];
        for (int r = n - 1; r >= 0; r--) {
            double s = b[r];
            for (int c = r + 1; c < n; c++) s -= a[r][c] * x[c];
            x[r] = s / a[r][r];
        }
        return x;
    }

    public static int[][] diferenciaContraFondo(int[][][] c) {
        int h = c[0].length, w = c[0][0].length;
        double[][] coef = new double[3][];
        for (int k = 0; k < 3; k++) coef[k] = ajustarFondo(c[k], 0.08);
        double[][] d = new double[h][w];
        double max = 1e-9;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                double u = (double) x / w, v = (double) y / h;
                double[] a = {1, u, v, u * u, u * v, v * v};
                double s = 0;
                for (int k = 0; k < 3; k++) {
                    double fondo = 0;
                    for (int i = 0; i < 6; i++) fondo += coef[k][i] * a[i];
                    s += Math.pow(c[k][y][x] - fondo, 2);
                }
                d[y][x] = Math.sqrt(s);
                max = Math.max(max, d[y][x]);
            }
        int[][] r = new int[h][w];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                r[y][x] = ImagenUtil.clamp(255 * d[y][x] / max);
        return r;
    }

    public static Etapas procesar(BufferedImage original) {
        Etapas e = new Etapas();
        int[][][] c = canales(original);
        for (int k = 0; k < 3; k++) c[k] = reducir(c[k]);
        e.gris = reducir(ImagenUtil.aMatrizGris(original));
        e.diferencia = diferenciaContraFondo(c);
        e.suavizada = ConvolucionInterpolacion.mediana(e.diferencia, 5);
        e.binaria = binarizar(e.suavizada);
        int r = Math.max(1, Math.max(e.gris.length, e.gris[0].length) / 200);
        e.mascara = rellenarHuecos(componenteMayor(cerradura(apertura(e.binaria, r), r)));
        e.caracteristicas = caracteristicas(e.mascara, e);
        return e;
    }

    public static double[] caracteristicas(int[][] m, Etapas e) {
        double area = RotacionTraslacionEscala.momento(m, 0, 0);
        if (area < 10) return new double[NOMBRES_CARACTERISTICAS.length];
        double[] c = RotacionTraslacionEscala.centroide(m);
        double mu20 = RotacionTraslacionEscala.momentoCentral(m, 2, 0, c[0], c[1]);
        double mu02 = RotacionTraslacionEscala.momentoCentral(m, 0, 2, c[0], c[1]);
        double mu11 = RotacionTraslacionEscala.momentoCentral(m, 1, 1, c[0], c[1]);

        double raiz = Math.sqrt((mu20 - mu02) * (mu20 - mu02) + 4 * mu11 * mu11);
        double l1 = (mu20 + mu02 + raiz) / 2, l2 = (mu20 + mu02 - raiz) / 2;
        double elongacion = Math.sqrt(l1 / Math.max(l2, 1e-9));

        double theta = 0.5 * Math.atan2(2 * mu11, mu20 - mu02);
        double ct = Math.cos(theta), st = Math.sin(theta);
        double minU = Double.MAX_VALUE, maxU = -Double.MAX_VALUE, minV = Double.MAX_VALUE, maxV = -Double.MAX_VALUE;
        for (int y = 0; y < m.length; y++)
            for (int x = 0; x < m[0].length; x++) {
                if (m[y][x] == 0) continue;
                double dx = x - c[0], dy = y - c[1];
                double u = dx * ct + dy * st, v = -dx * st + dy * ct;
                minU = Math.min(minU, u); maxU = Math.max(maxU, u);
                minV = Math.min(minV, v); maxV = Math.max(maxV, v);
            }
        double largo = maxU - minU + 1, ancho = maxV - minV + 1;
        double rectangularidad = area / (largo * ancho);
        double p = perimetro(m);
        double compacidad = p * p / (4 * Math.PI * area);

        double[] hu = RotacionTraslacionEscala.huLog(RotacionTraslacionEscala.hu(m));

        if (e != null) {
            e.centroide = c;
            e.angulo = theta;
            e.largo = largo;
            e.ancho = ancho;
        }
        return new double[]{elongacion, rectangularidad, compacidad, hu[0], hu[1], hu[2], hu[3]};
    }

    public static void guardarCSV(List<Muestra> muestras, String ruta) throws IOException {
        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(ruta), StandardCharsets.UTF_8))) {
            pw.print("archivo,clase");
            for (String n : NOMBRES_CARACTERISTICAS) pw.print("," + n);
            pw.println();
            for (Muestra s : muestras) {
                pw.print(s.archivo.replace(",", "_") + "," + s.clase);
                for (double v : s.x) pw.print(String.format(Locale.US, ",%.6f", v));
                pw.println();
            }
        }
    }

    public static List<Muestra> leerCSV(String ruta) throws IOException {
        List<Muestra> lista = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(ruta), StandardCharsets.UTF_8))) {
            br.readLine();
            String linea;
            while ((linea = br.readLine()) != null) {
                if (linea.isBlank()) continue;
                String[] t = linea.split(",");
                double[] x = new double[t.length - 2];
                for (int i = 0; i < x.length; i++) x[i] = Double.parseDouble(t[i + 2]);
                lista.add(new Muestra(t[0], t[1], x));
            }
        }
        return lista;
    }

    public static class Clasificador {
        final double[] media, desv;
        final Map<String, double[]> prototipos = new LinkedHashMap<>();
        final List<Muestra> normalizadas = new ArrayList<>();
        final int k;

        public Clasificador(List<Muestra> entrenamiento) {
            this(entrenamiento, 3);
        }

        public Clasificador(List<Muestra> entrenamiento, int k) {
            this.k = k;
            int d = entrenamiento.get(0).x.length;
            media = new double[d];
            desv = new double[d];
            for (Muestra s : entrenamiento)
                for (int j = 0; j < d; j++) media[j] += s.x[j] / entrenamiento.size();
            for (Muestra s : entrenamiento)
                for (int j = 0; j < d; j++) desv[j] += Math.pow(s.x[j] - media[j], 2) / entrenamiento.size();
            for (int j = 0; j < d; j++) desv[j] = Math.max(Math.sqrt(desv[j]), 1e-9);

            Map<String, Integer> cuenta = new HashMap<>();
            for (Muestra s : entrenamiento) {
                double[] z = normalizar(s.x);
                double[] m = prototipos.computeIfAbsent(s.clase, c -> new double[d]);
                for (int j = 0; j < d; j++) m[j] += z[j];
                cuenta.merge(s.clase, 1, Integer::sum);
            }
            for (Map.Entry<String, double[]> en : prototipos.entrySet())
                for (int j = 0; j < d; j++) en.getValue()[j] /= cuenta.get(en.getKey());
            for (Muestra s : entrenamiento) normalizadas.add(new Muestra(s.archivo, s.clase, normalizar(s.x)));
        }

        double[] normalizar(double[] x) {
            double[] z = new double[x.length];
            for (int j = 0; j < x.length; j++) z[j] = (x[j] - media[j]) / desv[j];
            return z;
        }

        public Map<String, Double> distancias(double[] x) {
            double[] z = normalizar(x);
            Map<String, Double> r = new LinkedHashMap<>();
            for (Map.Entry<String, double[]> en : prototipos.entrySet()) {
                double s = 0;
                for (int j = 0; j < z.length; j++) s += Math.pow(z[j] - en.getValue()[j], 2);
                r.put(en.getKey(), Math.sqrt(s));
            }
            return r;
        }

        public List<Map.Entry<Muestra, Double>> vecinos(double[] x) {
            double[] z = normalizar(x);
            List<Map.Entry<Muestra, Double>> lista = new ArrayList<>();
            for (Muestra s : normalizadas) {
                double d = 0;
                for (int j = 0; j < z.length; j++) d += Math.pow(z[j] - s.x[j], 2);
                lista.add(new AbstractMap.SimpleEntry<>(s, Math.sqrt(d)));
            }
            lista.sort(Map.Entry.comparingByValue());
            return lista.subList(0, Math.min(k, lista.size()));
        }

        public String clasificar(double[] x) {
            Map<String, Integer> votos = new LinkedHashMap<>();
            Map<String, Double> sumaDist = new HashMap<>();
            for (Map.Entry<Muestra, Double> v : vecinos(x)) {
                votos.merge(v.getKey().clase, 1, Integer::sum);
                sumaDist.merge(v.getKey().clase, v.getValue(), Double::sum);
            }
            String mejor = null;
            for (String c : votos.keySet()) {
                if (mejor == null || votos.get(c) > votos.get(mejor)
                        || (votos.get(c).equals(votos.get(mejor)) && sumaDist.get(c) < sumaDist.get(mejor)))
                    mejor = c;
            }
            return mejor;
        }

        public String clasificarDistanciaMinima(double[] x) {
            String mejor = null;
            double menor = Double.MAX_VALUE;
            for (Map.Entry<String, Double> en : distancias(x).entrySet())
                if (en.getValue() < menor) { menor = en.getValue(); mejor = en.getKey(); }
            return mejor;
        }
    }

    public static void validacionDejandoUnoFuera(List<Muestra> muestras) {
        List<String> clases = new ArrayList<>();
        for (Muestra s : muestras) if (!clases.contains(s.clase)) clases.add(s.clase);
        String[] metodos = {"Distancia minima a la media", "k-NN (k=3)"};
        for (int m = 0; m < metodos.length; m++) {
            int[][] confusion = new int[clases.size()][clases.size()];
            int aciertos = 0;
            System.out.println(metodos[m] + ":");
            for (int i = 0; i < muestras.size(); i++) {
                List<Muestra> resto = new ArrayList<>(muestras);
                Muestra prueba = resto.remove(i);
                Clasificador clf = new Clasificador(resto);
                String pred = m == 0 ? clf.clasificarDistanciaMinima(prueba.x) : clf.clasificar(prueba.x);
                confusion[clases.indexOf(prueba.clase)][clases.indexOf(pred)]++;
                if (pred.equals(prueba.clase)) aciertos++;
                else System.out.println("  Error: " + prueba.archivo + " es " + prueba.clase + ", se clasifico como " + pred);
            }
            System.out.printf("  Validacion dejando uno fuera: %d/%d = %.1f%%%n",
                    aciertos, muestras.size(), 100.0 * aciertos / muestras.size());
            System.out.printf("  %-14s", "real \\ pred");
            for (String c : clases) System.out.printf("%10s", c);
            System.out.println();
            for (int i = 0; i < clases.size(); i++) {
                System.out.printf("  %-14s", clases.get(i));
                for (int j = 0; j < clases.size(); j++) System.out.printf("%10d", confusion[i][j]);
                System.out.println();
            }
        }
    }

    public static void entrenar(String carpeta, String csv) throws IOException {
        File raiz = new File(carpeta);
        File[] subcarpetas = raiz.listFiles(File::isDirectory);
        if (subcarpetas == null || subcarpetas.length < 2)
            throw new IOException("La carpeta debe tener al menos dos subcarpetas, por ejemplo lapiz/ y otro/");
        Arrays.sort(subcarpetas);
        List<Muestra> muestras = new ArrayList<>();
        for (File sub : subcarpetas) {
            File[] imgs = sub.listFiles((d, n) -> n.toLowerCase().matches(".*\\.(png|jpg|jpeg|bmp|gif)"));
            if (imgs == null) continue;
            Arrays.sort(imgs);
            for (File f : imgs) {
                Etapas e = procesar(ImagenUtil.cargar(f.getPath()));
                muestras.add(new Muestra(f.getName(), sub.getName(), e.caracteristicas));
                System.out.printf("%-10s %-28s", sub.getName(), f.getName());
                for (double v : e.caracteristicas) System.out.printf(Locale.US, " %8.3f", v);
                System.out.println();
            }
        }
        guardarCSV(muestras, csv);
        System.out.println("Vectores de caracteristicas guardados en " + csv + " (" + muestras.size() + " muestras)");
        validacionDejandoUnoFuera(muestras);
    }

    public static BufferedImage dibujarResultado(Etapas e, String etiqueta, boolean esLapiz) {
        BufferedImage img = ImagenUtil.desdeMatrizGris(e.gris);
        int h = e.mascara.length, w = e.mascara[0].length;
        Color color = esLapiz ? new Color(0, 200, 0) : new Color(220, 0, 0);
        for (int y = 1; y < h - 1; y++)
            for (int x = 1; x < w - 1; x++)
                if (e.mascara[y][x] == 1 && (e.mascara[y - 1][x] == 0 || e.mascara[y + 1][x] == 0
                        || e.mascara[y][x - 1] == 0 || e.mascara[y][x + 1] == 0))
                    img.setRGB(x, y, color.getRGB());
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (e.centroide != null) {
            double cx = e.centroide[0], cy = e.centroide[1];
            double ux = Math.cos(e.angulo), uy = Math.sin(e.angulo);
            g.setColor(Color.YELLOW);
            g.setStroke(new BasicStroke(2));
            g.drawLine((int) (cx - ux * e.largo / 2), (int) (cy - uy * e.largo / 2),
                    (int) (cx + ux * e.largo / 2), (int) (cy + uy * e.largo / 2));
            g.setColor(Color.CYAN);
            g.drawLine((int) (cx + uy * e.ancho / 2), (int) (cy - ux * e.ancho / 2),
                    (int) (cx - uy * e.ancho / 2), (int) (cy + ux * e.ancho / 2));
        }
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(14, w / 18)));
        g.setColor(Color.BLACK);
        g.drawString(etiqueta, 9, g.getFont().getSize() + 7);
        g.setColor(color);
        g.drawString(etiqueta, 8, g.getFont().getSize() + 6);
        g.dispose();
        return img;
    }

    public static void clasificar(String rutaImagen, String csv, String claseObjetivo) throws IOException {
        List<Muestra> entrenamiento = leerCSV(csv);
        Clasificador clf = new Clasificador(entrenamiento);
        Etapas e = procesar(ImagenUtil.cargar(rutaImagen));

        System.out.println("Caracteristicas:");
        for (int i = 0; i < NOMBRES_CARACTERISTICAS.length; i++)
            System.out.printf(Locale.US, "  %-16s %10.4f%n", NOMBRES_CARACTERISTICAS[i], e.caracteristicas[i]);
        System.out.println("Distancia a cada clase (caracteristicas normalizadas):");
        for (Map.Entry<String, Double> en : clf.distancias(e.caracteristicas).entrySet())
            System.out.printf(Locale.US, "  %-16s %10.4f%n", en.getKey(), en.getValue());

        System.out.println("3 vecinos mas cercanos:");
        for (Map.Entry<Muestra, Double> v : clf.vecinos(e.caracteristicas))
            System.out.printf(Locale.US, "  %-28s %-8s %8.4f%n", v.getKey().archivo, v.getKey().clase, v.getValue());
        System.out.println("Distancia minima a la media dice: " + clf.clasificarDistanciaMinima(e.caracteristicas));

        String clase = clf.clasificar(e.caracteristicas);
        boolean esLapiz = clase.equalsIgnoreCase(claseObjetivo);
        String etiqueta = esLapiz ? "ES UN LAPIZ" : "NO ES UN LAPIZ (" + clase + ")";
        System.out.println("Resultado: " + etiqueta);

        String[] titulos = {"1. Gris", "2. Diferencia de color vs fondo", "3. Mediana 5x5", "4. Otsu",
                "5. Morfologia + componente mayor", "6. Resultado"};
        BufferedImage[] imgs = {
                ImagenUtil.desdeMatrizGris(e.gris),
                ImagenUtil.desdeMatrizGris(e.diferencia),
                ImagenUtil.desdeMatrizGris(e.suavizada),
                mascaraAImagen(e.binaria),
                mascaraAImagen(e.mascara),
                dibujarResultado(e, etiqueta, esLapiz)
        };
        for (int i = 0; i < imgs.length; i++) {
            String nombre = titulos[i].toLowerCase().replaceAll("[^a-z0-9]+", "_");
            ImagenUtil.guardar(imgs[i], "salida/clasificacion/" + i + "_" + nombre + ".png");
        }
        ImagenUtil.mostrar("Proceso de clasificacion: " + etiqueta, titulos, imgs);
    }

    private static BufferedImage mascaraAImagen(int[][] m) {
        int[][] g = new int[m.length][m[0].length];
        for (int y = 0; y < m.length; y++)
            for (int x = 0; x < m[0].length; x++)
                g[y][x] = m[y][x] * 255;
        return ImagenUtil.desdeMatrizGris(g);
    }

    public static void main(String[] args) throws IOException {
        if (args.length >= 2 && args[0].equalsIgnoreCase("entrenar")) {
            entrenar(args[1], args.length > 2 ? args[2] : "caracteristicas.csv");
        } else if (args.length >= 2 && args[0].equalsIgnoreCase("clasificar")) {
            clasificar(args[1], args.length > 2 ? args[2] : "caracteristicas.csv",
                    args.length > 3 ? args[3] : "lapiz");
        } else {
            System.out.println("Uso:");
            System.out.println("  java claseAI.ProcesoClasificacion entrenar <carpeta> [caracteristicas.csv]");
            System.out.println("      <carpeta> con subcarpetas por clase: lapiz/ y otro/");
            System.out.println("  java claseAI.ProcesoClasificacion clasificar <imagen> [caracteristicas.csv] [lapiz]");
        }
    }
}
