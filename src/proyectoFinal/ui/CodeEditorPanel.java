package proyectoFinal.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.CaretEvent;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Element;
import javax.swing.text.Highlighter;

/** Editor oscuro con números de línea, resaltado de sintaxis y barra de estado. */
final class CodeEditorPanel extends JPanel {
    // El StyledDocument permite aplicar colores al texto; sourceArea es el editor visible,
    // mientras lineNumbers y las etiquetas muestran posición y cantidad de líneas.
    private final DefaultStyledDocument document = new DefaultStyledDocument();
    private final JTextPane sourceArea = new JTextPane(document);
    private final JTextArea lineNumbers = new JTextArea("1");
    private final JLabel positionLabel = new JLabel("Ln 1, Col 1");
    private final JLabel lineCountLabel = new JLabel("1 línea");
    private JLabel fileChip;
    private Runnable exampleListener = () -> { };
    private final Timer refreshTimer;
    private final Highlighter.HighlightPainter linePainter =
            new DefaultHighlighter.DefaultHighlightPainter(new Color(74, 124, 186, 30));
    private Object lineHighlight;
    private boolean styling;

    CodeEditorPanel() {
        super(new BorderLayout(0, 9));
        setOpaque(false);

        Font codeFont = Theme.mono(Font.PLAIN, 14);
        sourceArea.setFont(codeFont);
        sourceArea.setForeground(Theme.EDITOR_TEXT);
        sourceArea.setCaretColor(Theme.CYAN);
        sourceArea.setSelectionColor(new Color(47, 92, 148));
        sourceArea.setSelectedTextColor(Color.WHITE);
        sourceArea.setMargin(new java.awt.Insets(0, 0, 0, 0));
        sourceArea.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        sourceArea.setOpaque(false);

        lineNumbers.setFont(codeFont);
        lineNumbers.setForeground(new Color(104, 126, 160));
        lineNumbers.setOpaque(false);
        lineNumbers.setEditable(false);
        lineNumbers.setFocusable(false);
        lineNumbers.setLineWrap(false);
        lineNumbers.setMargin(new java.awt.Insets(0, 0, 0, 0));
        lineNumbers.setBorder(BorderFactory.createEmptyBorder(14, 12, 14, 10));
        lineNumbers.setPreferredSize(new Dimension(56, 0));

        RoundedScrollPane scroll = new RoundedScrollPane(sourceArea, Theme.CARD_INNER, 14);
        scroll.setRowHeaderView(lineNumbers);
        scroll.getRowHeader().setOpaque(false);
        add(scroll, BorderLayout.CENTER);
        add(createFooter(), BorderLayout.SOUTH);

        refreshTimer = new Timer(60, event -> refresh());
        refreshTimer.setRepeats(false);

        // Agrupa cambios rápidos de escritura antes de volver a colorear el código,
        // evitando recalcular el resaltado por cada carácter inmediatamente.
        sourceArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { changed(); }
            @Override public void removeUpdate(DocumentEvent event) { changed(); }
            @Override public void changedUpdate(DocumentEvent event) {
                if (!styling) refreshTimer.restart();
            }
        });

        sourceArea.addCaretListener(this::caretMoved);
        sourceArea.getInputMap().put(KeyStroke.getKeyStroke("TAB"), "insert-four-spaces");
        sourceArea.getActionMap().put("insert-four-spaces", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) {
                sourceArea.replaceSelection("    ");
            }
        });

        sourceArea.setText(defaultExample());
        sourceArea.setCaretPosition(0);
        updateLineNumbers();
        SwingUtilities.invokeLater(this::refresh);
    }

    private void changed() {
        // Mantiene sincronizados los números de línea y programa el resaltado actualizado.
        updateLineNumbers();
        refreshTimer.restart();
    }

    private JPanel createFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        positionLabel.setFont(Theme.ui(Font.PLAIN, 11));
        positionLabel.setForeground(Theme.TEXT_DIM);
        lineCountLabel.setFont(Theme.ui(Font.PLAIN, 11));
        lineCountLabel.setForeground(Theme.TEXT_DIM);
        JLabel separator = new JLabel("•");
        separator.setFont(Theme.ui(Font.PLAIN, 11));
        separator.setForeground(new Color(70, 88, 116));
        left.add(positionLabel);
        left.add(separator);
        left.add(lineCountLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        fileChip = Theme.chip("SIN TÍTULO", Theme.CYAN);
        fileChip.setToolTipText("Archivo actual");
        ModernButton example = new ModernButton("Ejemplo", Theme.CYAN,
                ModernButton.Glyph.SPARKLE);
        example.setToolTipText("Restaurar el programa de ejemplo");
        example.addActionListener(event -> resetExample());
        right.add(fileChip);
        right.add(example);

        footer.add(left, BorderLayout.WEST);
        footer.add(right, BorderLayout.EAST);
        return footer;
    }

    String getSource() {
        return sourceArea.getText();
    }

    void setSource(String source) {
        sourceArea.setText(source);
        sourceArea.setCaretPosition(0);
    }

    void resetExample() {
        setSource(defaultExample());
        sourceArea.requestFocusInWindow();
        exampleListener.run();
    }

    void setExampleListener(Runnable listener) {
        this.exampleListener = listener == null ? () -> { } : listener;
    }

    void setFileName(String name) {
        if (fileChip == null) return;
        String display = name == null || name.trim().isEmpty() ? "SIN TÍTULO" : name;
        String trimmed = display.length() > 22 ? display.substring(0, 19) + "..." : display;
        fileChip.setText(trimmed);
        fileChip.setToolTipText(display);
        fileChip.revalidate();
        fileChip.repaint();
    }

    private void caretMoved(CaretEvent event) {
        updateCaretLabel();
        highlightCurrentLine();
    }

    private void updateCaretLabel() {
        Element root = document.getDefaultRootElement();
        int caret = sourceArea.getCaretPosition();
        int lineIndex = root.getElementIndex(caret);
        Element line = root.getElement(lineIndex);
        int column = caret - line.getStartOffset() + 1;
        positionLabel.setText("Ln " + (lineIndex + 1) + ", Col " + Math.max(1, column));
    }

    private void highlightCurrentLine() {
        Highlighter highlighter = sourceArea.getHighlighter();
        if (lineHighlight != null) {
            highlighter.removeHighlight(lineHighlight);
            lineHighlight = null;
        }
        Element root = document.getDefaultRootElement();
        int caret = sourceArea.getCaretPosition();
        Element line = root.getElement(root.getElementIndex(caret));
        int start = line.getStartOffset();
        int end = Math.max(start, line.getEndOffset() - 1);
        if (end <= start) return;
        try {
            lineHighlight = highlighter.addHighlight(start, end, linePainter);
        } catch (BadLocationException ignored) {
            // El documento cambió justo antes de pintar la línea actual.
        }
    }

    private void updateLineNumbers() {
        int count = Math.max(1, document.getDefaultRootElement().getElementCount());
        int digits = Integer.toString(count).length();
        StringBuilder numbers = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            String value = Integer.toString(i);
            for (int pad = value.length(); pad < digits; pad++) numbers.append(' ');
            numbers.append(value).append('\n');
        }
        lineNumbers.setText(numbers.toString());
        lineCountLabel.setText(count + (count == 1 ? " línea" : " líneas"));
    }

    private void refresh() {
        styling = true;
        try {
            SyntaxHighlighter.apply(document);
        } catch (BadLocationException ignored) {
            // Si el documento se editó durante el resaltado se reintenta al siguiente cambio.
        } finally {
            styling = false;
        }
        updateLineNumbers();
        updateCaretLabel();
        highlightCurrentLine();
    }

    private String defaultExample() {
        return "public class Ejemplo {\n"
                + "    public static void main(String[] args) {\n"
                + "        int edad = 20;\n"
                + "        double promedio = 9.5;\n"
                + "        String mensaje = \"Hola \" + edad;\n"
                + "        boolean aprobado = promedio >= 6.0;\n"
                + "\n"
                + "        if (aprobado) {\n"
                + "            System.out.println(mensaje);\n"
                + "        } else {\n"
                + "            System.out.println(\"Sigue intentando\");\n"
                + "        }\n"
                + "    }\n"
                + "}\n";
    }
}
