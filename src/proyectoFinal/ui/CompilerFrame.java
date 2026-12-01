package proyectoFinal.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RadialGradientPaint;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;
import proyectoFinal.app.CompilerService;
import proyectoFinal.lexer.LexerResult;
import proyectoFinal.model.AnalysisResult;

/** Ventana principal del compilador con editor y vistas independientes de resultados. */
public final class CompilerFrame extends JFrame {
    private static final String BASE_TITLE = "Compilador Java · Estudio de Análisis";

    private final CompilerService compiler = new CompilerService();
    private final CodeEditorPanel editor = new CodeEditorPanel();
    private final ResultsPanel results = new ResultsPanel();
    private final JLabel status = new JLabel("Listo para analizar código Java.");
    private final StatusDot statusDot = new StatusDot();
    private File currentFile;

    public CompilerFrame() {
        super(BASE_TITLE);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        int width = Math.min(1460, Math.max(1000, screen.width - 80));
        int height = Math.min(900, Math.max(620, screen.height - 100));
        setMinimumSize(new Dimension(Math.min(1080, width), Math.min(640, height)));
        setSize(width, height);
        setLocationRelativeTo(null);
        setIconImage(createAppIcon());

        JPanel root = new BackgroundPanel(new BorderLayout());
        root.add(createHeader(), BorderLayout.NORTH);
        root.add(createWorkspace(), BorderLayout.CENTER);
        root.add(createStatusBar(), BorderLayout.SOUTH);
        setContentPane(root);

        editor.setExampleListener(() -> setStatus(
                "Ejemplo restaurado. Presiona Analizar para ver los resultados.", Theme.CYAN));

        bind(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK),
                "analyze-source", this::analyzeSource);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK),
                "save-source", this::saveSource);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK),
                "open-source", this::openSource);
    }

    private void bind(KeyStroke keyStroke, String name, Runnable action) {
        JRootPane rootPane = getRootPane();
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(keyStroke, name);
        rootPane.getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                action.run();
            }
        });
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(20, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(20, 24, 10, 24));

        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        brand.setOpaque(false);
        brand.add(new LogoMark());

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        JLabel title = new JLabel("Compilador Java");
        title.setFont(Theme.ui(Font.BOLD, 24));
        title.setForeground(Theme.TEXT);
        JLabel edition = Theme.chip("EDUCATIVO", Theme.CYAN);
        titleRow.add(title);
        titleRow.add(edition);

        JLabel subtitle = new JLabel("Análisis léxico · sintáctico · semántico en tiempo real");
        subtitle.setFont(Theme.ui(Font.PLAIN, 12));
        subtitle.setForeground(Theme.TEXT_MUTED);

        titles.add(titleRow);
        titles.add(Box.createVerticalStrut(2));
        titles.add(subtitle);
        brand.add(titles);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        actions.setOpaque(false);

        ModernButton open = new ModernButton("Abrir", Theme.BLUE, ModernButton.Glyph.OPEN);
        open.setToolTipText("Abrir un archivo de código (Ctrl + O)");
        open.addActionListener(event -> openSource());

        ModernButton save = new ModernButton("Guardar", Theme.GREEN, ModernButton.Glyph.SAVE);
        save.setToolTipText("Guardar el código actual (Ctrl + S)");
        save.addActionListener(event -> saveSource());

        ModernButton clear = new ModernButton("Limpiar", Theme.RED, ModernButton.Glyph.ERASE);
        clear.setToolTipText("Vaciar el editor");
        clear.addActionListener(event -> clearEditor());

        ModernButton tokens = new ModernButton("Tokens", Theme.VIOLET, ModernButton.Glyph.TABLE);
        tokens.setToolTipText("Mostrar solo los tokens reconocidos");
        tokens.addActionListener(event -> showTokenTable());

        ModernButton analyze = new ModernButton("Analizar",
                ModernButton.Variant.PRIMARY, ModernButton.Glyph.PLAY, true);
        analyze.setToolTipText("Ejecuta las tres etapas del compilador (Ctrl + Enter)");
        analyze.addActionListener(event -> analyzeSource());

        actions.add(open);
        actions.add(save);
        actions.add(clear);
        actions.add(separator());
        actions.add(tokens);
        actions.add(separator());
        actions.add(analyze);

        header.add(brand, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JComponent separator() {
        JComponent line = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(new Color(255, 255, 255, 30));
                g2.fillRoundRect(getWidth() / 2, 7, 1,
                        Math.max(0, getHeight() - 14), 1, 1);
                g2.dispose();
            }
        };
        line.setOpaque(false);
        line.setPreferredSize(new Dimension(9, 30));
        return line;
    }

    private JComponent createWorkspace() {
        JPanel editorCard = createCard(
                "Código fuente",
                "Escribe o pega el programa que quieres analizar.",
                "</>", Theme.CYAN, "EDITOR", editor);
        JPanel resultCard = createCard(
                "Resultados del análisis",
                "Explora cada salida en las pestañas.",
                "≡", Theme.VIOLET, "7 VISTAS", results);

        ModernSplitPane split = new ModernSplitPane(
                javax.swing.JSplitPane.HORIZONTAL_SPLIT, editorCard, resultCard);
        split.setResizeWeight(0.42);
        split.setBorder(BorderFactory.createEmptyBorder(6, 22, 10, 22));
        return split;
    }

    private JPanel createCard(String titleText, String subtitleText, String glyph,
                              Color accent, String chipText, Component content) {
        JPanel card = new RoundedPanel(new BorderLayout(0, 12), 20, accent);
        card.setBorder(BorderFactory.createEmptyBorder(18, 18, 16, 18));

        JPanel heading = new JPanel(new BorderLayout(12, 0));
        heading.setOpaque(false);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);
        left.add(new IconTile(glyph, accent));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel(titleText);
        title.setFont(Theme.ui(Font.BOLD, 16));
        title.setForeground(Theme.TEXT);
        JLabel subtitle = new JLabel(subtitleText);
        subtitle.setFont(Theme.ui(Font.PLAIN, 11));
        subtitle.setForeground(Theme.TEXT_MUTED);
        titles.add(title);
        titles.add(Box.createVerticalStrut(1));
        titles.add(subtitle);
        left.add(titles);

        JPanel chipWrap = new JPanel(new GridBagLayout());
        chipWrap.setOpaque(false);
        chipWrap.add(Theme.chip(chipText, accent));

        heading.add(left, BorderLayout.WEST);
        heading.add(chipWrap, BorderLayout.EAST);

        card.add(heading, BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JPanel createStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(14, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(new Color(5, 9, 18, 205));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 14));
                g2.fillRect(0, 0, getWidth(), 1);
                g2.dispose();
            }
        };
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        left.setOpaque(false);
        status.setFont(Theme.ui(Font.PLAIN, 12));
        status.setForeground(Theme.TEXT_MUTED);
        left.add(statusDot);
        left.add(status);

        JLabel hint = new JLabel("Ctrl + Enter analizar  ·  Ctrl + S guardar  ·  Ctrl + O abrir");
        hint.setFont(Theme.ui(Font.PLAIN, 11));
        hint.setForeground(Theme.TEXT_DIM);

        bar.add(left, BorderLayout.WEST);
        bar.add(hint, BorderLayout.EAST);
        return bar;
    }

    private void analyzeSource() {
        // La ventana delega el trabajo del compilador al servicio y solo coordina la vista.
        long start = System.nanoTime();
        AnalysisResult result = compiler.analyze(editor.getSource());
        long millis = Math.max(1, Math.round((System.nanoTime() - start) / 1_000_000.0));

        results.showAnalysis(result);
        int errorCount = result.getLexer().getDiagnostics().size()
                + result.getParser().getDiagnostics().size()
                + result.getSemantic().getDiagnostics().size();
        results.selectErrorsIfPresent(errorCount > 0);

        if (errorCount == 0) {
            setStatus("Análisis correcto: no se encontraron errores · " + millis + " ms",
                    Theme.GREEN);
        } else {
            setStatus("Análisis terminado con " + errorCount
                    + " error(es) · revisa la pestaña Errores · " + millis + " ms", Theme.RED);
        }
    }

    private void showTokenTable() {
        // El botón Tokens ejecuta solo el lexer; no depende de que el programa sea sintácticamente válido.
        LexerResult result = compiler.tokenize(editor.getSource());
        results.showTokens(result);
        results.selectTokensTab();
        if (result.getDiagnostics().isEmpty()) {
            int count = Math.max(0, result.getTokens().size() - 1);
            setStatus("Tabla de tokens generada: " + count + " tokens.", Theme.CYAN);
        } else {
            setStatus("Tabla generada con " + result.getDiagnostics().size()
                    + " error(es) léxico(s); usa Analizar código para ver sugerencias.",
                    Theme.AMBER);
        }
    }

    private void openSource() {
        JFileChooser chooser = createFileChooser();
        chooser.setDialogTitle("Abrir código fuente");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = chooser.getSelectedFile();
        try {
            String source = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            if (source.startsWith("\uFEFF")) source = source.substring(1);
            source = source.replace("\r\n", "\n").replace('\r', '\n');
            editor.setSource(source);
            updateFileState(file);
            setStatus("Código cargado desde " + file.getName() + ".", Theme.BLUE);
        } catch (IOException exception) {
            showFileError("No se pudo abrir el archivo.", exception);
        }
    }

    private void saveSource() {
        File target = currentFile;
        if (target == null) {
            JFileChooser chooser = createFileChooser();
            chooser.setDialogTitle("Guardar código fuente");
            chooser.setSelectedFile(new File("Programa.java"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

            target = chooser.getSelectedFile();
            if (!hasSourceExtension(target.getName())) {
                File parent = target.getParentFile();
                target = new File(parent == null ? new File(".") : parent,
                        target.getName() + ".java");
            }
            if (target.exists()) {
                int option = JOptionPane.showConfirmDialog(this,
                        "El archivo " + target.getName() + " ya existe.\n¿Deseas sobrescribirlo?",
                        "Sobrescribir archivo", JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE);
                if (option != JOptionPane.YES_OPTION) return;
            }
        }

        try {
            Files.write(target.toPath(),
                    editor.getSource().getBytes(StandardCharsets.UTF_8));
            updateFileState(target);
            setStatus("Código guardado en " + target.getName() + ".", Theme.GREEN);
        } catch (IOException exception) {
            showFileError("No se pudo guardar el archivo.", exception);
        }
    }

    private JFileChooser createFileChooser() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Código fuente Java (*.java, *.txt)", "java", "txt"));
        return chooser;
    }

    private boolean hasSourceExtension(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".java") || lower.endsWith(".txt");
    }

    private void showFileError(String message, IOException exception) {
        String detail = exception.getMessage() == null ? "" : "\n\n" + exception.getMessage();
        JOptionPane.showMessageDialog(this, message + detail,
                "Error de archivo", JOptionPane.ERROR_MESSAGE);
    }

    private void updateFileState(File file) {
        currentFile = file;
        if (file == null) {
            setTitle(BASE_TITLE);
            editor.setFileName(null);
        } else {
            setTitle(BASE_TITLE + " · " + file.getName());
            editor.setFileName(file.getName());
        }
    }

    private void clearEditor() {
        editor.setSource("");
        updateFileState(null);
        setStatus("Editor vacío. Escribe código o usa Ejemplo para comenzar.", Theme.AMBER);
        editor.requestFocusInWindow();
    }

    private void setStatus(String text, Color color) {
        status.setText(text);
        status.setForeground(Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.35f));
        statusDot.setColor(color);
    }

    private BufferedImage createAppIcon() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();
        Theme.aa(g2);
        g2.setPaint(new GradientPaint(0, 0, Theme.CYAN, 64, 64, Theme.VIOLET));
        g2.fillRoundRect(2, 2, 60, 60, 18, 18);
        g2.setColor(new Color(255, 255, 255, 80));
        g2.drawRoundRect(4, 4, 56, 56, 15, 15);
        g2.setColor(new Color(5, 15, 30));
        g2.setFont(Theme.mono(Font.BOLD, 26));
        FontMetrics metrics = g2.getFontMetrics();
        String glyph = "</>";
        g2.drawString(glyph, (64 - metrics.stringWidth(glyph)) / 2,
                (64 - metrics.getHeight()) / 2 + metrics.getAscent());
        g2.dispose();
        return image;
    }

    /** Fondo con degradado, auroras de color y una retícula de puntos muy sutil. */
    private static final class BackgroundPanel extends JPanel {
        BackgroundPanel(BorderLayout layout) {
            super(layout);
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.aa(g2);
            int w = getWidth();
            int h = getHeight();

            g2.setPaint(new GradientPaint(0, 0, Theme.BG_TOP, 0, h, Theme.BG_BOTTOM));
            g2.fillRect(0, 0, w, h);

            glow(g2, w * 0.10f, h * 0.02f, w * 0.52f, Theme.CYAN, 26);
            glow(g2, w * 0.96f, h * 0.10f, w * 0.42f, Theme.VIOLET, 24);
            glow(g2, w * 0.58f, h * 1.02f, w * 0.55f, Theme.BLUE, 18);

            g2.setColor(new Color(255, 255, 255, 9));
            for (int x = 26; x < w; x += 36) {
                for (int y = 26; y < h; y += 36) {
                    g2.fillRect(x, y, 1, 1);
                }
            }
            g2.dispose();
        }

        private void glow(Graphics2D g2, float cx, float cy, float radius,
                          Color color, int alpha) {
            if (radius <= 0) return;
            RadialGradientPaint paint = new RadialGradientPaint(
                    new Point2D.Float(cx, cy), radius,
                    new float[] { 0f, 1f },
                    new Color[] { Theme.alpha(color, alpha), Theme.alpha(color, 0) });
            g2.setPaint(paint);
            g2.fill(new Ellipse2D.Float(cx - radius, cy - radius, radius * 2, radius * 2));
        }
    }

    private static final class LogoMark extends JComponent {
        LogoMark() {
            setPreferredSize(new Dimension(48, 48));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.aa(g2);
            int w = getWidth();
            int h = getHeight();

            g2.setColor(new Color(34, 211, 238, 36));
            g2.fillRoundRect(-3, -3, w + 6, h + 6, 18, 18);
            g2.setPaint(new GradientPaint(0, 0, Theme.CYAN, w, h, Theme.VIOLET));
            g2.fillRoundRect(0, 0, w, h, 14, 14);
            g2.setColor(new Color(255, 255, 255, 80));
            g2.drawRoundRect(1, 1, w - 2, h - 2, 12, 12);

            g2.setColor(new Color(5, 15, 30));
            g2.setFont(Theme.mono(Font.BOLD, 19));
            FontMetrics metrics = g2.getFontMetrics();
            String glyph = "</>";
            g2.drawString(glyph, (w - metrics.stringWidth(glyph)) / 2,
                    (h - metrics.getHeight()) / 2 + metrics.getAscent());
            g2.dispose();
        }
    }

    private static final class IconTile extends JComponent {
        private final String glyph;
        private final Color accent;

        IconTile(String glyph, Color accent) {
            this.glyph = glyph;
            this.accent = accent;
            setPreferredSize(new Dimension(34, 34));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(Theme.alpha(accent, 30));
            g2.fillRoundRect(-2, -2, w + 4, h + 4, 14, 14);
            g2.setPaint(new GradientPaint(0, 0, accent,
                    w, h, Theme.mix(accent, Theme.VIOLET, 0.45f)));
            g2.fillRoundRect(0, 0, w, h, 11, 11);
            g2.setColor(new Color(255, 255, 255, 65));
            g2.drawRoundRect(1, 1, w - 2, h - 2, 9, 9);
            g2.setColor(new Color(5, 15, 30));
            g2.setFont(Theme.mono(Font.BOLD, 12));
            FontMetrics metrics = g2.getFontMetrics();
            g2.drawString(glyph, (w - metrics.stringWidth(glyph)) / 2,
                    (h - metrics.getHeight()) / 2 + metrics.getAscent());
            g2.dispose();
        }
    }

    /** Punto de estado con un anillo que respira suavemente. */
    private static final class StatusDot extends JComponent {
        private Color color = Theme.GREEN;
        private float phase;
        private final Timer timer;

        StatusDot() {
            setPreferredSize(new Dimension(14, 14));
            setOpaque(false);
            timer = new Timer(45, event -> {
                phase += 0.075f;
                if (phase > Math.PI * 2) phase -= (float) (Math.PI * 2);
                repaint();
            });
            timer.start();
        }

        void setColor(Color color) {
            this.color = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.aa(g2);
            int cx = getWidth() / 2;
            int cy = getHeight() / 2;
            float breath = (float) ((Math.sin(phase) + 1) / 2);

            g2.setColor(Theme.alpha(color, Math.round(30 + 30 * breath)));
            g2.fillOval(cx - 7, cy - 7, 14, 14);
            g2.setColor(color);
            g2.fillOval(cx - 3, cy - 3, 6, 6);
            g2.setColor(new Color(255, 255, 255, 170));
            g2.fillOval(cx - 2, cy - 2, 2, 2);
            g2.dispose();
        }
    }
}
