package proyectoFinal.ui;

import java.awt.Font;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

/** Resaltado de sintaxis ligero para el editor (sin dependencias externas). */
final class SyntaxHighlighter {
    private static final Set<String> KEYWORDS = new HashSet<>(Arrays.asList(
            "abstract", "assert", "break", "case", "catch", "class", "const", "continue",
            "default", "do", "else", "enum", "extends", "final", "finally", "for", "goto",
            "if", "implements", "import", "instanceof", "interface", "native", "new",
            "package", "private", "protected", "public", "return", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient",
            "try", "volatile", "while", "true", "false", "null", "var", "record", "yield"));

    private static final AttributeSet PLAIN = style(Theme.EDITOR_TEXT, false, false);
    private static final AttributeSet KEYWORD = style(Theme.EDITOR_KEYWORD, true, false);
    private static final AttributeSet TYPE = style(Theme.EDITOR_TYPE, false, false);
    private static final AttributeSet STRING = style(Theme.EDITOR_STRING, false, false);
    private static final AttributeSet NUMBER = style(Theme.EDITOR_NUMBER, false, false);
    private static final AttributeSet COMMENT = style(Theme.EDITOR_COMMENT, false, true);
    private static final AttributeSet ANNOTATION = style(Theme.EDITOR_ANNOTATION, false, false);
    private static final AttributeSet OPERATOR = style(Theme.EDITOR_OPERATOR, false, false);

    private static final String OPERATORS = "+-*/%=<>!&|^~?:;,.(){}[]";

    private SyntaxHighlighter() { }

    private static AttributeSet style(java.awt.Color color, boolean bold, boolean italic) {
        SimpleAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setForeground(attributes, color);
        StyleConstants.setBold(attributes, bold);
        StyleConstants.setItalic(attributes, italic);
        StyleConstants.setFontFamily(attributes, "Consolas");
        StyleConstants.setFontSize(attributes, 14);
        return attributes;
    }

    static void apply(DefaultStyledDocument document) throws BadLocationException {
        String text = document.getText(0, document.getLength());
        if (text.isEmpty()) return;

        document.setCharacterAttributes(0, text.length(), PLAIN, true);

        int index = 0;
        int length = text.length();
        while (index < length) {
            char current = text.charAt(index);
            char next = index + 1 < length ? text.charAt(index + 1) : '\0';

            if (current == '/' && next == '/') {
                int start = index;
                index += 2;
                while (index < length && text.charAt(index) != '\n') index++;
                paint(document, start, index - start, COMMENT);
            } else if (current == '/' && next == '*') {
                int start = index;
                index += 2;
                while (index + 1 < length
                        && !(text.charAt(index) == '*' && text.charAt(index + 1) == '/')) {
                    index++;
                }
                index = Math.min(length, index + 2);
                paint(document, start, index - start, COMMENT);
            } else if (current == '"') {
                int start = index++;
                boolean escaped = false;
                while (index < length) {
                    char value = text.charAt(index);
                    if (escaped) {
                        escaped = false;
                    } else if (value == '\\') {
                        escaped = true;
                    } else if (value == '"') {
                        index++;
                        break;
                    } else if (value == '\n') {
                        break;
                    }
                    index++;
                }
                paint(document, start, index - start, STRING);
            } else if (current == '\'') {
                int start = index++;
                boolean escaped = false;
                while (index < length) {
                    char value = text.charAt(index);
                    if (escaped) {
                        escaped = false;
                    } else if (value == '\\') {
                        escaped = true;
                    } else if (value == '\'') {
                        index++;
                        break;
                    } else if (value == '\n') {
                        break;
                    }
                    index++;
                }
                paint(document, start, index - start, STRING);
            } else if (Character.isDigit(current)) {
                int start = index++;
                while (index < length) {
                    char value = text.charAt(index);
                    if (Character.isLetterOrDigit(value) || value == '.' || value == '_') {
                        index++;
                    } else {
                        break;
                    }
                }
                paint(document, start, index - start, NUMBER);
            } else if (current == '@' && index + 1 < length
                    && Character.isJavaIdentifierStart(text.charAt(index + 1))) {
                int start = index++;
                while (index < length && Character.isJavaIdentifierPart(text.charAt(index))) index++;
                paint(document, start, index - start, ANNOTATION);
            } else if (Character.isJavaIdentifierStart(current)) {
                int start = index++;
                while (index < length && Character.isJavaIdentifierPart(text.charAt(index))) index++;
                String word = text.substring(start, index);
                if (KEYWORDS.contains(word)) {
                    paint(document, start, index - start, KEYWORD);
                } else if (Character.isUpperCase(current)) {
                    paint(document, start, index - start, TYPE);
                }
            } else if (OPERATORS.indexOf(current) >= 0) {
                int start = index++;
                while (index < length && OPERATORS.indexOf(text.charAt(index)) >= 0) index++;
                paint(document, start, index - start, OPERATOR);
            } else {
                index++;
            }
        }
    }

    private static void paint(DefaultStyledDocument document, int start, int length,
                              AttributeSet attributes) {
        if (length <= 0) return;
        document.setCharacterAttributes(start, length, attributes, true);
    }

    static Font editorFont() {
        return Theme.mono(Font.PLAIN, 14);
    }
}
