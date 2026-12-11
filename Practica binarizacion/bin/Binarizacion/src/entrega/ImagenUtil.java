package entrega;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

public final class ImagenUtil {
    private ImagenUtil() { }

    public static BufferedImage cargarDesdeArgsODialogo(String[] args) throws IOException {
        File archivo;
        if (args.length > 0) {
            archivo = new File(args[0]);
        } else {
            JFileChooser fc = new JFileChooser(new File("."));
            fc.setDialogTitle("Selecciona una imagen");
            if (fc.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                throw new IOException("No se seleccionó ninguna imagen");
            }
            archivo = fc.getSelectedFile();
        }
        return cargar(archivo.getPath());
    }

    public static BufferedImage cargar(String ruta) throws IOException {
        BufferedImage img = ImageIO.read(new File(ruta));
        if (img == null) throw new IOException("Formato no soportado: " + ruta);
        BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.drawImage(img, 0, 0, null);
        g.dispose();
        return rgb;
    }

    public static void guardar(BufferedImage img, String ruta) throws IOException {
        File f = new File(ruta);
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        ImageIO.write(img, "png", f);
    }

    public static int rojo(int rgb)  { return (rgb >> 16) & 0xFF; }
    public static int verde(int rgb) { return (rgb >> 8) & 0xFF; }
    public static int azul(int rgb)  { return rgb & 0xFF; }

    public static int empacar(int r, int g, int b) {
        return (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    public static int clamp(double v) {
        return clamp((int) Math.round(v));
    }

    public static int[][] aMatrizGris(BufferedImage img) {
        int h = img.getHeight(), w = img.getWidth();
        int[][] m = new int[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = img.getRGB(x, y);
                m[y][x] = clamp(0.299 * rojo(p) + 0.587 * verde(p) + 0.114 * azul(p));
            }
        }
        return m;
    }

    public static BufferedImage desdeMatrizGris(int[][] m) {
        int h = m.length, w = m[0].length;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = clamp(m[y][x]);
                img.setRGB(x, y, empacar(v, v, v));
            }
        }
        return img;
    }

    public static int[] histograma(int[][] m) {
        int[] h = new int[256];
        for (int[] fila : m) for (int v : fila) h[clamp(v)]++;
        return h;
    }

    public static BufferedImage dibujarHistograma(int[] h, int... umbrales) {
        int ancho = 512, alto = 300;
        BufferedImage img = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, ancho, alto);
        int max = 1;
        for (int v : h) max = Math.max(max, v);
        g.setColor(Color.DARK_GRAY);
        for (int k = 0; k < 256; k++) {
            int barra = (int) ((long) h[k] * (alto - 10) / max);
            g.fillRect(k * 2, alto - barra, 2, barra);
        }
        g.setColor(Color.RED);
        g.setStroke(new BasicStroke(2));
        for (int t : umbrales) g.drawLine(t * 2, 0, t * 2, alto);
        g.dispose();
        return img;
    }

    public static void mostrar(String tituloVentana, String[] titulos, BufferedImage[] imgs) {
        SwingUtilities.invokeLater(() -> {
            int columnas = Math.min(4, imgs.length);
            JPanel panel = new JPanel(new GridLayout(0, columnas, 8, 8));
            panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
            for (int i = 0; i < imgs.length; i++) {
                Image esc = escalarParaVista(imgs[i], 300);
                JLabel lbl = new JLabel(titulos[i], new ImageIcon(esc), SwingConstants.CENTER);
                lbl.setVerticalTextPosition(SwingConstants.BOTTOM);
                lbl.setHorizontalTextPosition(SwingConstants.CENTER);
                panel.add(lbl);
            }
            JFrame f = new JFrame(tituloVentana);
            f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            f.add(new JScrollPane(panel));
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }

    private static Image escalarParaVista(BufferedImage img, int max) {
        double k = Math.min(1.0, (double) max / Math.max(img.getWidth(), img.getHeight()));
        return img.getScaledInstance((int) (img.getWidth() * k), (int) (img.getHeight() * k), Image.SCALE_SMOOTH);
    }
}
