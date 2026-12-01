package proyectoFinal.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import proyectoFinal.lexer.LexerResult;
import proyectoFinal.lexer.Token;
import proyectoFinal.lexer.TokenTableFormatter;
import proyectoFinal.model.AnalysisResult;
import proyectoFinal.model.Diagnostic;
import proyectoFinal.parser.AstNode;
import proyectoFinal.parser.DerivationTreeFormatter;
import proyectoFinal.semantic.ExpressionTreeFormatter;
import proyectoFinal.semantic.SemanticResult;
import proyectoFinal.semantic.SymbolEntry;

/** Vistas de salida en pestañas; no contiene reglas de análisis del compilador. */
final class ResultsPanel extends JPanel {
    private static final int TAB_SUMMARY = 0;
    private static final int TAB_TOKENS = 1;
    private static final int TAB_ERRORS = 2;

    private final SegmentedTabs tabs = new SegmentedTabs();
    private final SummaryView summary = new SummaryView();
    private final JTable tokenTable = createTable();
    private final JTable errorTable = createTable();
    private final JTextArea derivationTree = createTextArea();
    private final JTextArea syntaxTree = createTextArea();
    private final JTextArea expressionTrees = createTextArea();
    private final JTable symbolTable = createTable();
    private final JTable addressTable = createTable();

    ResultsPanel() {
        super(new BorderLayout());
        setOpaque(false);

        addTab("Resumen", summary);
        addTab("Tokens", tokenTable);
        addTab("Errores", errorTable);
        addTab("Derivación", derivationTree);
        addTab("Árbol sintáctico", syntaxTree);
        addTab("Árbol de expresiones", expressionTrees);
        addTab("Símbolos", symbolTable);
        addTab("Direcciones", addressTable);
        tabs.setTabToolTip(0, "Resumen general del análisis");
        tabs.setTabToolTip(1, "Tabla de tokens reconocidos con su patrón");
        tabs.setTabToolTip(2, "Diagnósticos léxicos, sintácticos y semánticos");
        tabs.setTabToolTip(3, "Árbol de derivación según las producciones de la gramática");
        tabs.setTabToolTip(4, "Árbol sintáctico (AST) del programa");
        tabs.setTabToolTip(5, "Árbol de expresiones del programa");
        tabs.setTabToolTip(6, "Tabla de símbolos y variables");
        tabs.setTabToolTip(7, "Direcciones de memoria asignadas a las variables");
        add(tabs, BorderLayout.CENTER);
    }

    void showAnalysis(AnalysisResult result) {
        // Actualiza todas las vistas desde el resultado común de las tres etapas.
        showTokens(result.getLexer());
        showDiagnostics(allDiagnostics(result));
        AstNode root = result.getParser().getRoot();
        derivationTree.setText(DerivationTreeFormatter.format(root));
        syntaxTree.setText(root == null ? "No se pudo construir el árbol por errores en la estructura principal."
                : root.toTreeString());
        expressionTrees.setText(ExpressionTreeFormatter.format(root));
        showSymbols(result.getSemantic());

        List<Diagnostic> errors = allDiagnostics(result);
        int tokens = Math.max(0, result.getLexer().getTokens().size() - 1);
        summary.update(tokens, errors.size(), result.getSemantic().getSymbols().size(),
                count(errors, Diagnostic.Category.LEXICO),
                count(errors, Diagnostic.Category.SINTACTICO),
                count(errors, Diagnostic.Category.SEMANTICO));
        tabs.setBadge(TAB_ERRORS, errors.size());
        tabs.setSelectedIndex(TAB_SUMMARY);
    }

    void showTokens(LexerResult result) {
        // EOF es un marcador interno para el parser, por eso no se muestra como lexema de usuario.
        String[] columns = { "Lexema", "Categoría", "Patrón", "Línea", "Columna" };
        DefaultTableModel model = model(columns);
        for (Token token : result.getTokens()) {
            if (!"EOF".equals(token.getType().name())) {
                model.addRow(new Object[] { token.getLexeme(), token.getType(),
                        TokenTableFormatter.patternFor(token), token.getLine(), token.getColumn() });
            }
        }
        tokenTable.setModel(model);
        sizeColumns(tokenTable, 190, 140, 230, 60, 70);
        showDiagnostics(result.getDiagnostics());
    }

    void selectTokensTab() {
        tabs.setSelectedIndex(TAB_TOKENS);
    }

    void selectErrorsIfPresent(boolean hasErrors) {
        if (hasErrors) tabs.setSelectedIndex(TAB_ERRORS);
    }

    private void showDiagnostics(List<Diagnostic> diagnostics) {
        DefaultTableModel model = model(new String[] {
                "Clasificación", "Línea", "Columna", "Descripción", "Sugerencia" });
        for (Diagnostic diagnostic : diagnostics) {
            model.addRow(new Object[] { diagnostic.getCategory(), diagnostic.getLine(),
                    diagnostic.getColumn(), diagnostic.getDescription(),
                    diagnostic.getSuggestion() });
        }
        errorTable.setModel(model);
        sizeColumns(errorTable, 120, 60, 70, 320, 320);
        tabs.setBadge(TAB_ERRORS, diagnostics.size());
    }

    private void showSymbols(SemanticResult result) {
        DefaultTableModel symbols = model(new String[] { "Nombre", "Tipo", "Valor", "Ámbito" });
        DefaultTableModel addresses = model(new String[] { "Dirección", "Nombre", "Tipo", "Ámbito" });
        for (SymbolEntry entry : result.getSymbols()) {
            symbols.addRow(new Object[] { entry.getName(), entry.getType(),
                    entry.getValue(), entry.getScope() });
            addresses.addRow(new Object[] { entry.getAddress(), entry.getName(),
                    entry.getType(), entry.getScope() });
        }
        symbolTable.setModel(symbols);
        addressTable.setModel(addresses);
        sizeColumns(symbolTable, 150, 130, 170, 150);
        sizeColumns(addressTable, 120, 160, 130, 150);
    }

    private List<Diagnostic> allDiagnostics(AnalysisResult result) {
        // Unifica las tres fuentes de errores y los ordena para presentarlos por ubicación.
        List<Diagnostic> all = new ArrayList<>();
        all.addAll(result.getLexer().getDiagnostics());
        all.addAll(result.getParser().getDiagnostics());
        all.addAll(result.getSemantic().getDiagnostics());
        all.sort((a, b) -> {
            int byLine = Integer.compare(a.getLine(), b.getLine());
            if (byLine != 0) return byLine;
            return Integer.compare(a.getColumn(), b.getColumn());
        });
        return all;
    }

    private int count(List<Diagnostic> diagnostics, Diagnostic.Category category) {
        int count = 0;
        for (Diagnostic diagnostic : diagnostics) {
            if (diagnostic.getCategory() == category) count++;
        }
        return count;
    }

    private DefaultTableModel model(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    private void addTab(String title, JComponent view) {
        JScrollPane scroll = new RoundedScrollPane(view, Theme.CARD_INNER, 14);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        if (view instanceof JTable) {
            JTable table = (JTable) view;
            table.setFillsViewportHeight(true);
            scroll.getViewport().setBackground(Theme.CARD_INNER);
        } else {
            view.setOpaque(false);
            scroll.getViewport().setBackground(Theme.CARD_INNER);
        }
        tabs.addTab(title, scroll);
    }

    private JTable createTable() {
        ModernTable table = new ModernTable(model(new String[0]));
        table.setFont(Theme.ui(Font.PLAIN, 12));
        table.setRowHeight(30);
        table.setForeground(new Color(200, 215, 234));
        table.setBackground(Theme.CARD_INNER);
        table.setShowGrid(false);
        table.setIntercellSpacing(new java.awt.Dimension(0, 0));
        table.setSelectionBackground(new Color(38, 74, 116));
        table.setSelectionForeground(Color.WHITE);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setDefaultRenderer(Object.class, new CellRenderer());

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setPreferredSize(new java.awt.Dimension(0, 34));
        header.setDefaultRenderer(new HeaderRenderer());
        return table;
    }

    private JTextArea createTextArea() {
        JTextArea text = new JTextArea();
        text.setEditable(false);
        text.setLineWrap(false);
        text.setOpaque(false);
        text.setFont(Theme.mono(Font.PLAIN, 13));
        text.setForeground(new Color(202, 217, 236));
        text.setCaretColor(Theme.CYAN);
        text.setSelectionColor(new Color(47, 92, 148));
        text.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        return text;
    }

    private void sizeColumns(JTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private static Color categoryColor(String value) {
        if ("LEXICO".equals(value)) return Theme.AMBER;
        if ("SINTACTICO".equals(value)) return Theme.BLUE;
        if ("SEMANTICO".equals(value)) return Theme.GREEN;
        return null;
    }

    private static final class HeaderRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(
                    table, value, selected, focused, row, column);
            label.setOpaque(true);
            label.setBackground(new Color(24, 37, 62));
            label.setForeground(new Color(158, 182, 212));
            label.setFont(Theme.ui(Font.BOLD, 11));
            label.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                    BorderFactory.createEmptyBorder(0, 10, 0, 10)));
            label.setHorizontalAlignment(LEFT);
            return label;
        }
    }

    private static final class CellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(
                    table, value, selected, focused, row, column);
            label.setOpaque(true);
            label.setFont(Theme.ui(Font.PLAIN, 12));
            if (selected) {
                label.setBackground(new Color(38, 74, 116));
                label.setForeground(Color.WHITE);
            } else {
                label.setBackground(row % 2 == 0
                        ? Theme.CARD_INNER : new Color(15, 25, 44));
                String text = value == null ? "" : value.toString();
                Color category = column == 0 ? categoryColor(text) : null;
                label.setForeground(category != null ? category : new Color(200, 215, 234));
                if (category != null) label.setFont(Theme.ui(Font.BOLD, 11));
            }
            label.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            label.setHorizontalAlignment(value instanceof Number ? RIGHT : LEFT);
            return label;
        }
    }

    private static final class ModernTable extends JTable {
        ModernTable(DefaultTableModel model) {
            super(model);
        }

        @Override
        public void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getRowCount() == 0) {
                String message = "Sin datos para mostrar";
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                Theme.aa(g2);
                g2.setFont(Theme.ui(Font.PLAIN, 12));
                g2.setColor(Theme.TEXT_DIM);
                java.awt.FontMetrics metrics = g2.getFontMetrics();
                int x = (getWidth() - metrics.stringWidth(message)) / 2;
                int y = Math.max(30, getHeight() / 3);
                g2.drawString(message, x, y);
                g2.dispose();
            }
        }
    }
}
