package proyectoFinal.parser;

import java.util.ArrayList;
import java.util.List;

/**
 * Construye el árbol de derivación del programa usando las producciones de la
 * gramática documentada en el README. Se muestra en una pestaña independiente
 * del árbol sintáctico (AST), para que la evaluación pueda revisar ambos.
 */
public final class DerivationTreeFormatter {
    /** Niveles de precedencia de la gramática de expresiones. */
    private static final String[] LEVELS = {
            "expresion",
            "expresionOr",
            "expresionAnd",
            "expresionIgualdad",
            "expresionRelacional",
            "expresionAditiva",
            "expresionMultiplicativa",
            "expresionUnaria",
            "primaria"
    };

    private DerivationTreeFormatter() { }

    public static String format(AstNode root) {
        // Convierte el AST en una vista con nombres de producciones gramaticales.
        if (root == null) {
            return "No se pudo construir el árbol de derivación porque el código tiene errores estructurales.\n"
                    + "Corrige primero los errores de sintaxis y vuelve a analizar.";
        }
        StringBuilder out = new StringBuilder();
        render(programa(root), out, "", true);
        return out.toString();
    }

    private static Node programa(AstNode root) {
        Node programa = new Node("programa");
        // package e import son encabezados del programa, no parte del cuerpo de la clase.
        for (AstNode header : root.getChildren()) {
            if ("Package".equals(header.getKind()) || "Import".equals(header.getKind())) {
                programa.add(terminal(header.getKind().toLowerCase(), header.getValue()));
            }
        }
        programa.add(clase(root));
        return programa;
    }

    private static Node clase(AstNode root) {
        Node clase = new Node("clase");
        clase.add(terminal("public"));
        clase.add(terminal("class"));
        clase.add(terminal("IDENTIFICADOR", root.getValue()));
        clase.add(terminal("{"));
        AstNode main = first(root, "MainMethod");
        if (main != null) clase.add(metodoPrincipal(main));
        clase.add(terminal("}"));
        return clase;
    }

    private static Node metodoPrincipal(AstNode main) {
        Node method = new Node("metodoPrincipal");
        for (String token : new String[] { "public", "static", "void", "main", "(", "String", "[", "]" }) {
            method.add(terminal(token));
        }
        method.add(terminal("IDENTIFICADOR"));
        method.add(terminal(")"));
        AstNode body = first(main, "Block");
        if (body != null) method.add(bloque(body));
        return method;
    }

    private static Node bloque(AstNode block) {
        Node node = new Node("bloque");
        node.add(terminal("{"));
        for (AstNode statement : block.getChildren()) {
            Node sentencia = new Node("sentencia");
            sentencia.add(sentencia(statement));
            node.add(sentencia);
        }
        node.add(terminal("}"));
        return node;
    }

    private static Node sentencia(AstNode statement) {
        // Cada kind del AST se traduce a la producción correspondiente de la gramática.
        switch (statement.getKind()) {
            case "Declaration": return declaracion(statement);
            case "DeclarationGroup": return declaracionGrupo(statement);
            case "Switch": return switchTree(statement);
            case "Break": return new Node("break");
            case "For": return forTree(statement);
            case "ArrayAssignment": return arrayAssignment(statement);
            case "Increment": return new Node("actualizacion", statement.getValue() + operatorOf(statement));
            case "Assignment": return asignacion(statement);
            case "Print": return impresion(statement);
            case "If": return condicional(statement);
            case "While": return cicloMientras(statement);
            case "Block": return bloque(statement);
            default: return new Node(statement.getKind());
        }
    }

    private static Node declaracion(AstNode declaration) {
        Node node = new Node("declaracion");
        String[] parts = declaration.getValue().split(" ", 2);
        Node tipo = new Node("tipo");
        tipo.add(terminal(parts[0]));
        node.add(tipo);
        node.add(terminal("IDENTIFICADOR", parts.length > 1 ? parts[1] : ""));
        if (!declaration.getChildren().isEmpty()) {
            node.add(terminal("="));
            node.add(expresion(declaration.getChildren().get(0)));
        }
        node.add(terminal(";"));
        return node;
    }

    private static Node declaracionGrupo(AstNode group) {
        Node node = new Node("declaracion");
        Node type = new Node("tipo");
        type.add(terminal(group.getValue()));
        node.add(type);
        for (int i = 0; i < group.getChildren().size(); i++) {
            if (i > 0) node.add(terminal(","));
            AstNode declaration = group.getChildren().get(i);
            String[] parts = declaration.getValue().split(" ", 2);
            node.add(terminal("IDENTIFICADOR", parts.length > 1 ? parts[1] : ""));
            if (!declaration.getChildren().isEmpty()) {
                node.add(terminal("="));
                node.add(expresion(declaration.getChildren().get(0)));
            }
        }
        node.add(terminal(";"));
        return node;
    }

    private static Node asignacion(AstNode assignment) {
        Node node = new Node("asignacion");
        node.add(terminal("IDENTIFICADOR", assignment.getValue()));
        node.add(terminal("="));
        if (!assignment.getChildren().isEmpty()) node.add(expresion(assignment.getChildren().get(0)));
        node.add(terminal(";"));
        return node;
    }

    private static Node impresion(AstNode print) {
        Node node = new Node("impresion");
        for (String token : new String[] { "System", ".", "out", ".", print.getValue(), "(" }) {
            node.add(terminal(token));
        }
        if (!print.getChildren().isEmpty()) node.add(expresion(print.getChildren().get(0)));
        node.add(terminal(")"));
        node.add(terminal(";"));
        return node;
    }

    private static Node switchTree(AstNode switchNode) {
        Node node = new Node("switch");
        node.add(terminal("switch"));
        node.add(terminal("("));
        if (!switchNode.getChildren().isEmpty()) node.add(expresion(switchNode.getChildren().get(0)));
        node.add(terminal(")"));
        node.add(terminal("{"));
        for (int i = 1; i < switchNode.getChildren().size(); i++) {
            AstNode caseNode = switchNode.getChildren().get(i);
            Node branch = new Node("case");
            if ("default".equals(caseNode.getValue())) {
                branch.add(terminal("default"));
            } else {
                branch.add(terminal("case"));
                if (!caseNode.getChildren().isEmpty()) branch.add(expresion(caseNode.getChildren().get(0)));
            }
            branch.add(terminal(":"));
            int firstBody = "default".equals(caseNode.getValue()) ? 0 : 1;
            for (int j = firstBody; j < caseNode.getChildren().size(); j++) {
                branch.add(sentencia(caseNode.getChildren().get(j)));
            }
            node.add(branch);
        }
        node.add(terminal("}"));
        return node;
    }

    private static Node forTree(AstNode loop) {
        Node node = new Node("for");
        node.add(terminal("for"));
        node.add(terminal("("));
        AstNode initializer = loop.getChildren().get(0);
        if ("Declaration".equals(initializer.getKind())) {
            String[] parts = initializer.getValue().split(" ", 2);
            node.add(terminal(parts[0]));
            node.add(terminal("IDENTIFICADOR", parts.length > 1 ? parts[1] : ""));
            if (!initializer.getChildren().isEmpty()) {
                node.add(terminal("="));
                node.add(expresion(initializer.getChildren().get(0)));
            }
        } else if ("Assignment".equals(initializer.getKind())) {
            node.add(asignacionFor(initializer));
        }
        node.add(terminal(";"));
        AstNode condition = loop.getChildren().get(1);
        if (!"Empty".equals(condition.getKind())) node.add(expresion(condition));
        node.add(terminal(";"));
        AstNode update = loop.getChildren().get(2);
        if ("Increment".equals(update.getKind())) {
            node.add(terminal("IDENTIFICADOR", update.getValue()));
            node.add(terminal(operatorOf(update)));
        } else if ("Assignment".equals(update.getKind())) {
            node.add(asignacionFor(update));
        }
        node.add(terminal(")"));
        node.add(bloque(loop.getChildren().get(3)));
        return node;
    }

    private static String operatorOf(AstNode increment) {
        return increment.getChildren().isEmpty() ? "++" : increment.getChildren().get(0).getValue();
    }

    private static Node asignacionFor(AstNode assignment) {
        Node node = new Node("asignacion");
        node.add(terminal("IDENTIFICADOR", assignment.getValue()));
        node.add(terminal("="));
        if (!assignment.getChildren().isEmpty()) node.add(expresion(assignment.getChildren().get(0)));
        return node;
    }

    private static Node arrayAssignment(AstNode assignment) {
        Node node = new Node("asignacionArreglo");
        node.add(terminal("IDENTIFICADOR", assignment.getValue()));
        node.add(terminal("["));
        node.add(expresion(assignment.getChildren().get(0)));
        node.add(terminal("]"));
        node.add(terminal("="));
        node.add(expresion(assignment.getChildren().get(1)));
        node.add(terminal(";"));
        return node;
    }

    private static Node condicional(AstNode conditional) {
        Node node = new Node("condicional");
        node.add(terminal("if"));
        node.add(terminal("("));
        if (!conditional.getChildren().isEmpty()) node.add(expresion(conditional.getChildren().get(0)));
        node.add(terminal(")"));
        if (conditional.getChildren().size() > 1) node.add(bloque(conditional.getChildren().get(1)));
        if (conditional.getChildren().size() > 2) {
            node.add(terminal("else"));
            AstNode alternative = conditional.getChildren().get(2);
            if ("Block".equals(alternative.getKind())) {
                node.add(bloque(alternative));
            } else {
                Node sentencia = new Node("sentencia");
                sentencia.add(sentencia(alternative));
                node.add(sentencia);
            }
        }
        return node;
    }

    private static Node cicloMientras(AstNode loop) {
        Node node = new Node("cicloMientras");
        node.add(terminal("while"));
        node.add(terminal("("));
        if (!loop.getChildren().isEmpty()) node.add(expresion(loop.getChildren().get(0)));
        node.add(terminal(")"));
        if (loop.getChildren().size() > 1) node.add(bloque(loop.getChildren().get(1)));
        return node;
    }

    private static Node expresion(AstNode expression) {
        Node node = new Node("expresion");
        node.add(derive(expression, 1));
        return node;
    }

    private static Node derive(AstNode expression, int level) {
        if (expression == null) return new Node(LEVELS[Math.min(level, LEVELS.length - 1)]);
        if (level >= LEVELS.length) return primaria(expression);

        Node node = new Node(LEVELS[level]);
        int expressionLevel = levelOf(expression);

        if (expressionLevel != level) {
            node.add(derive(expression, level + 1));
            return node;
        }

        switch (expression.getKind()) {
            case "Binary": {
                List<AstNode> children = expression.getChildren();
                if (children.size() >= 2) {
                    AstNode left = children.get(0);
                    // Solo se reutiliza el mismo nivel cuando hay una cadena del
                    // mismo operador (asociatividad por la izquierda).
                    int leftLevel = levelOf(left) == level ? level : level + 1;
                    node.add(derive(left, leftLevel));
                    node.add(terminal(expression.getValue()));
                    node.add(derive(children.get(1), level + 1));
                }
                return node;
            }
            case "Unary": {
                node.add(terminal(expression.getValue()));
                if (!expression.getChildren().isEmpty()) {
                    AstNode operand = expression.getChildren().get(0);
                    node.add(derive(operand, "Unary".equals(operand.getKind()) ? 7 : 8));
                }
                return node;
            }
            case "Grouping": {
                node.add(terminal("("));
                if (!expression.getChildren().isEmpty()) node.add(expresion(expression.getChildren().get(0)));
                node.add(terminal(")"));
                return node;
            }
            case "Literal": {
                node.add(terminal("literal", expression.getValue()));
                return node;
            }
            case "Identifier": {
                node.add(terminal("IDENTIFICADOR", expression.getValue()));
                return node;
            }
            default:
                return primaria(expression);
        }
    }

    private static Node primaria(AstNode expression) {
        Node node = new Node("primaria");
        switch (expression.getKind()) {
            case "Literal":
                node.add(terminal("literal", expression.getValue()));
                break;
            case "Identifier":
                node.add(terminal("IDENTIFICADOR", expression.getValue()));
                break;
            case "Grouping":
                node.add(terminal("("));
                if (!expression.getChildren().isEmpty()) node.add(expresion(expression.getChildren().get(0)));
                node.add(terminal(")"));
                break;
            case "ArrayAccess":
                node.add(terminal("IDENTIFICADOR", expression.getValue()));
                node.add(terminal("["));
                if (!expression.getChildren().isEmpty()) node.add(expresion(expression.getChildren().get(0)));
                node.add(terminal("]"));
                break;
            case "ArrayCreation":
                node.add(terminal("new"));
                node.add(terminal(expression.getValue().replace("[]", "")));
                node.add(terminal("["));
                if (!expression.getChildren().isEmpty()) node.add(expresion(expression.getChildren().get(0)));
                node.add(terminal("]"));
                break;
            default:
                node.add(terminal(expression.getKind(), expression.getValue()));
                break;
        }
        return node;
    }

    private static int levelOf(AstNode expression) {
        switch (expression.getKind()) {
            case "Binary":
                switch (expression.getValue()) {
                    case "||": return 1;
                    case "&&": return 2;
                    case "==": case "!=": return 3;
                    case "<": case "<=": case ">": case ">=": return 4;
                    case "+": case "-": return 5;
                    case "*": case "/": case "%": return 6;
                    default: return 6;
                }
            case "Unary": return 7;
            case "Grouping": case "Literal": case "Identifier": case "ArrayAccess": return 8;
            default: return 8;
        }
    }

    private static AstNode first(AstNode parent, String kind) {
        for (AstNode child : parent.getChildren()) {
            if (kind.equals(child.getKind())) return child;
        }
        return null;
    }

    private static Node terminal(String label) {
        return new Node(label);
    }

    private static Node terminal(String label, String value) {
        return new Node(label, value == null ? "" : value);
    }

    private static void render(Node node, StringBuilder out, String prefix, boolean last) {
        out.append(prefix).append(last ? "└── " : "├── ").append(node.label);
        if (!node.value.isEmpty()) out.append(" → ").append(node.value);
        out.append('\n');
        String childPrefix = prefix + (last ? "    " : "│   ");
        for (int i = 0; i < node.children.size(); i++) {
            render(node.children.get(i), out, childPrefix, i == node.children.size() - 1);
        }
    }

    /** Nodo auxiliar para dibujar la derivación antes de convertirla a texto. */
    private static final class Node {
        private final String label;
        private final String value;
        private final List<Node> children = new ArrayList<>();

        private Node(String label) {
            this(label, "");
        }

        private Node(String label, String value) {
            this.label = label;
            this.value = value;
        }

        private void add(Node child) {
            children.add(child);
        }
    }
}
