package proyectoFinal.semantic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import proyectoFinal.model.Diagnostic;
import proyectoFinal.model.Diagnostic.Category;
import proyectoFinal.parser.AstNode;

/** Verifica nombres, ámbitos y tipos sobre el árbol construido por el parser. */
public final class SemanticAnalyzer {
    // Mantener centralizada esta lista facilita ampliar los tipos numéricos admitidos.
    private static final List<String> NUMERIC_TYPES = Arrays.asList("int", "float", "double");
    // symbols es la salida visible; scopes controla qué nombres están disponibles en cada bloque.
    private final List<SymbolEntry> symbols = new ArrayList<>();
    private final List<Diagnostic> diagnostics = new ArrayList<>();
    private final List<Scope> scopes = new ArrayList<>();
    private int nextAddress = 1000;
    private int nextScopeId = 1;
    private boolean scannerImported;

    public SemanticResult analyze(AstNode root) {
        // Primero detecta imports relevantes; luego recorre el AST y finalmente empaqueta
        // símbolos y diagnósticos para que la interfaz los presente.
        if (root != null) {
            for (AstNode child : root.getChildren()) {
                if ("Import".equals(child.getKind())
                        && ("java.util.Scanner".equals(child.getValue())
                        || "java.util.*".equals(child.getValue()))) {
                    scannerImported = true;
                }
            }
            visit(root);
        }
        return new SemanticResult(symbols, diagnostics);
    }

    private void visit(AstNode node) {
        switch (node.getKind()) {
            case "MainMethod":
                // El cuerpo principal crea el primer ámbito del programa.
                for (AstNode child : node.getChildren()) visitBlock(child, "main");
                break;
            case "Block":
                visitBlock(node, "bloque" + nextScopeId++);
                break;
            default:
                for (AstNode child : node.getChildren()) visit(child);
        }
    }

    private void visitBlock(AstNode block, String name) {
        // Cada bloque abre un ámbito hijo. Al salir se elimina de la pila de ámbitos,
        // haciendo que las variables locales dejen de estar disponibles.
        Scope parent = currentScope();
        String fullName = parent == null ? name : parent.name + "/" + name;
        Scope scope = new Scope(fullName, parent);
        scopes.add(scope);
        for (AstNode statement : block.getChildren()) analyzeStatement(statement);
        scopes.remove(scopes.size() - 1);
    }

    private void analyzeStatement(AstNode node) {
        // Despacha por tipo de nodo creado por Parser para aplicar sus reglas semánticas.
        switch (node.getKind()) {
            case "Declaration": analyzeDeclaration(node); break;
            case "Switch": analyzeSwitch(node); break;
            case "Break": break;
            case "DeclarationGroup":
                for (AstNode declaration : node.getChildren()) analyzeDeclaration(declaration);
                break;
            case "Assignment": analyzeAssignment(node); break;
            case "If": analyzeIf(node); break;
            case "While": analyzeWhile(node); break;
            case "For": analyzeFor(node); break;
            case "ArrayAssignment": analyzeArrayAssignment(node); break;
            case "Increment": analyzeIncrement(node); break;
            case "Block": visitBlock(node, "bloque" + nextScopeId++); break;
            case "Print":
                if (!node.getChildren().isEmpty()) evaluate(node.getChildren().get(0));
                break;
            default:
                for (AstNode child : node.getChildren()) analyzeStatement(child);
        }
    }

    private void analyzeDeclaration(AstNode declaration) {
        // La declaración valida duplicados e inicializador antes de registrar el símbolo.
        // Se conserva el símbolo aun si el inicializador es inválido para evitar errores en cascada.
        String[] parts = declaration.getValue().split(" ", 2);
        String type = parts[0];
        String name = parts.length > 1 ? parts[1] : "";
        Scope scope = currentScope();
        if (scope == null) return;
        if ("Scanner".equals(type) && !scannerImported) {
            report(declaration, "Scanner no está importado.",
                    "Agrega import java.util.Scanner; antes de la clase.");
        }
        if (scope.variables.containsKey(name)) {
            report(declaration, "La variable '" + name + "' ya fue declarada en este ámbito.",
                    "Cambia el nombre o elimina la declaración duplicada.");
            if (!declaration.getChildren().isEmpty()) evaluate(declaration.getChildren().get(0));
            return;
        }

        String value = "sin inicializar";
        if (!declaration.getChildren().isEmpty()) {
            Value initial = evaluate(declaration.getChildren().get(0));
            // Conserva el símbolo aunque su inicializador tenga errores, evitando falsos
            // reportes de "no declarada" en las instrucciones posteriores.
            if (!initial.valid) {
                declare(scope, name, type, "desconocido");
                return;
            }
            if (!isAssignable(type, initial.type)) {
                report(declaration, "No se puede asignar un valor de tipo " + initial.type
                                + " a la variable '" + name + "' de tipo " + type + ".",
                        "Usa una expresión de tipo " + type + " o una conversión compatible.");
                declare(scope, name, type, "desconocido");
                return;
            }
            value = initial.known ? stringify(convert(initial.value, type)) : "desconocido";
        }
        declare(scope, name, type, value);
    }

    private void analyzeAssignment(AstNode assignment) {
        // Una asignación requiere variable declarada y valor compatible con el tipo destino.
        if (assignment.getChildren().isEmpty()) return;
        String name = assignment.getValue();
        Value value = evaluate(assignment.getChildren().get(0));
        SymbolEntry symbol = resolve(name);
        if (symbol == null) {
            report(assignment, "La variable '" + name + "' no está declarada.",
                    "Declara '" + name + "' antes de asignarle un valor.");
            return;
        }
        if (!value.valid) return;
        if (!isAssignable(symbol.getType(), value.type)) {
            report(assignment, "Asignación incompatible: '" + name + "' es " + symbol.getType()
                            + " y la expresión es " + value.type + ".",
                    "Asigna un valor compatible con el tipo " + symbol.getType() + ".");
            return;
        }
        symbol.setValue(value.known ? stringify(convert(value.value, symbol.getType())) : "desconocido");
    }

    private void analyzeIf(AstNode node) {
        if (node.getChildren().isEmpty()) return;
        Value condition = evaluate(node.getChildren().get(0));
        requireBoolean(condition, node, "La condición de if debe ser boolean.");
        if (node.getChildren().size() > 1) visitBlock(node.getChildren().get(1), "if" + nextScopeId++);
        if (node.getChildren().size() > 2) {
            AstNode alternative = node.getChildren().get(2);
            if ("Block".equals(alternative.getKind())) visitBlock(alternative, "else" + nextScopeId++);
            else analyzeStatement(alternative);
        }
    }

    private void analyzeWhile(AstNode node) {
        if (node.getChildren().size() < 2) return;
        Value condition = evaluate(node.getChildren().get(0));
        requireBoolean(condition, node, "La condición de while debe ser boolean.");
        visitBlock(node.getChildren().get(1), "while" + nextScopeId++);
    }

    /** El inicializador del for vive en un ámbito que termina al salir del ciclo. */
    private void analyzeFor(AstNode node) {
        // El índice de control vive solo durante el for; se revisan inicio, condición,
        // cuerpo y actualización dentro de ese ámbito temporal.
        if (node.getChildren().size() < 4) return;
        Scope parent = currentScope();
        scopes.add(new Scope(parent == null ? "for" : parent.name + "/for", parent));
        AstNode initializer = node.getChildren().get(0);
        if (!"Empty".equals(initializer.getKind())) analyzeStatement(initializer);
        AstNode condition = node.getChildren().get(1);
        if (!"Empty".equals(condition.getKind())) {
            Value value = evaluate(condition);
            requireBoolean(value, condition, "La condición de for debe ser boolean.");
        }
        visitBlock(node.getChildren().get(3), "for-body" + nextScopeId++);
        AstNode update = node.getChildren().get(2);
        if (!"Empty".equals(update.getKind())) analyzeStatement(update);
        scopes.remove(scopes.size() - 1);
    }

    private void analyzeArrayAssignment(AstNode node) {
        if (node.getChildren().size() < 2) return;
        SymbolEntry array = resolve(node.getValue());
        Value index = evaluate(node.getChildren().get(0));
        Value assigned = evaluate(node.getChildren().get(1));
        if (array == null) {
            report(node, "El arreglo '" + node.getValue() + "' no está declarado.",
                    "Declara el arreglo antes de asignarle un elemento.");
            return;
        }
        if (!array.getType().endsWith("[]")) {
            report(node, "'" + node.getValue() + "' no es un arreglo.",
                    "Usa una variable declarada con un tipo como int[].");
            return;
        }
        if ("sin inicializar".equals(array.getValue())) {
            report(node, "El arreglo '" + node.getValue() + "' se usa sin inicializar.",
                    "Asígnale un arreglo con new antes de guardar elementos.");
        }
        if (index.valid && !"int".equals(index.type)) {
            report(node.getChildren().get(0), "El índice del arreglo debe ser int.", "Usa un número entero como índice.");
        }
        String elementType = array.getType().substring(0, array.getType().length() - 2);
        if (assigned.valid && !isAssignable(elementType, assigned.type)) {
            report(node, "El valor asignado no coincide con el tipo de elemento " + elementType + ".",
                    "Asigna un valor compatible con " + elementType + ".");
        }
        array.setValue("desconocido");
    }

    private void analyzeIncrement(AstNode node) {
        SymbolEntry symbol = resolve(node.getValue());
        if (symbol == null) {
            report(node, "La variable '" + node.getValue() + "' no está declarada.",
                    "Declara la variable antes de incrementarla o decrementarla.");
        } else if (!isNumeric(symbol.getType())) {
            report(node, "El incremento requiere una variable numérica.",
                    "Usa ++ o -- con una variable int, float o double.");
        } else if ("sin inicializar".equals(symbol.getValue())) {
            report(node, "La variable '" + node.getValue() + "' se usa sin inicializar.",
                    "Asigna un valor antes de incrementarla o decrementarla.");
        } else {
            symbol.setValue("desconocido");
        }
    }

    private void analyzeSwitch(AstNode node) {
        if (node.getChildren().isEmpty()) return;
        Value selector = evaluate(node.getChildren().get(0));
        if (selector.valid && !"int".equals(selector.type) && !"String".equals(selector.type)) {
            report(node, "switch requiere un selector int o String en esta versión.",
                    "Usa una variable int o String como selector.");
        }
        Scope parent = currentScope();
        Scope switchScope = new Scope(parent == null ? "switch" : parent.name + "/switch", parent);
        scopes.add(switchScope);
        java.util.Set<String> labels = new java.util.HashSet<>();
        for (int i = 1; i < node.getChildren().size(); i++) {
            AstNode caseNode = node.getChildren().get(i);
            int firstBody = 0;
            if ("case".equals(caseNode.getValue())) {
                if (caseNode.getChildren().isEmpty()) continue;
                Value label = evaluate(caseNode.getChildren().get(0));
                firstBody = 1;
                if (!label.valid || !label.known) {
                    report(caseNode, "El valor de case debe ser constante.", "Usa un literal constante en case.");
                } else if (selector.valid && !selector.type.equals(label.type)) {
                    report(caseNode, "El tipo de case no coincide con el selector de switch.",
                            "Usa valores case del mismo tipo que el selector.");
                }
                String key = label.type + ":" + String.valueOf(label.value);
                if (label.known && !labels.add(key)) {
                    report(caseNode, "El valor de case está duplicado.", "Usa un valor case distinto.");
                }
            } else if (!labels.add("default")) {
                report(caseNode, "Un switch no puede tener más de una etiqueta default.",
                        "Deja una sola etiqueta default.");
            }
            for (int j = firstBody; j < caseNode.getChildren().size(); j++) {
                analyzeStatement(caseNode.getChildren().get(j));
            }
        }
        scopes.remove(scopes.size() - 1);
    }

    private Value evaluate(AstNode expression) {
        // Evalúa recursivamente una expresión y devuelve tipo, validez y, si es posible,
        // su valor constante. Los casos concretos delegan en funciones especializadas.
        switch (expression.getKind()) {
            case "Literal": return literal(expression);
            case "Identifier": return identifier(expression);
            case "ScannerInitializer": return Value.unknown("Scanner");
            case "ScannerRead": return scannerRead(expression);
            case "ArrayCreation": return evaluateArrayCreation(expression);
            case "ArrayAccess": return evaluateArrayAccess(expression);
            case "Grouping": return expression.getChildren().isEmpty()
                    ? Value.invalid() : evaluate(expression.getChildren().get(0));
            case "Unary": return evaluateUnary(expression);
            case "Binary": return evaluateBinary(expression);
            default: return Value.invalid();
        }
    }

    private Value evaluateArrayCreation(AstNode node) {
        if (!node.getChildren().isEmpty()) {
            Value size = evaluate(node.getChildren().get(0));
            if (size.valid && !"int".equals(size.type)) {
                report(node, "El tamaño del arreglo debe ser int.", "Usa una expresión entera como tamaño.");
                return Value.invalid();
            }
            if (size.known && ((Number) size.value).intValue() < 0) {
                report(node, "El tamaño del arreglo no puede ser negativo.",
                        "Usa un tamaño mayor o igual a cero.");
                return Value.invalid();
            }
        }
        return Value.unknown(node.getValue());
    }

    private Value evaluateArrayAccess(AstNode node) {
        SymbolEntry array = resolve(node.getValue());
        if (array == null) {
            report(node, "El arreglo '" + node.getValue() + "' no está declarado.",
                    "Declara el arreglo antes de consultar sus elementos.");
            return Value.invalid();
        }
        if (!array.getType().endsWith("[]")) {
            report(node, "'" + node.getValue() + "' no es un arreglo.",
                    "Usa una variable declarada con un tipo como int[].");
            return Value.invalid();
        }
        if ("sin inicializar".equals(array.getValue())) {
            report(node, "El arreglo '" + node.getValue() + "' se usa sin inicializar.",
                    "Crea el arreglo antes de acceder a sus elementos.");
            return Value.invalid();
        }
        if (node.getChildren().isEmpty()) return Value.invalid();
        Value index = evaluate(node.getChildren().get(0));
        if (index.valid && !"int".equals(index.type)) {
            report(node.getChildren().get(0), "El índice del arreglo debe ser int.", "Usa un número entero como índice.");
            return Value.invalid();
        }
        return Value.unknown(array.getType().substring(0, array.getType().length() - 2));
    }

    private Value scannerRead(AstNode node) {
        int separator = node.getValue().indexOf('.');
        String name = separator < 0 ? node.getValue() : node.getValue().substring(0, separator);
        String method = separator < 0 ? "" : node.getValue().substring(separator + 1);
        SymbolEntry scanner = resolve(name);
        if (scanner == null) {
            report(node, "El Scanner '" + name + "' no está declarado.",
                    "Declara e inicializa Scanner antes de leer datos.");
            return Value.invalid();
        }
        if (!"Scanner".equals(scanner.getType())) {
            report(node, "'" + name + "' no es una variable Scanner.",
                    "Usa una variable de tipo Scanner para llamar next...().");
            return Value.invalid();
        }
        switch (method) {
            case "nextInt": return Value.unknown("int");
            case "nextDouble": return Value.unknown("double");
            case "nextLine":
            case "next": return Value.unknown("String");
            case "nextBoolean": return Value.unknown("boolean");
            default:
                report(node, "Método Scanner no reconocido: '" + method + "'.",
                        "Usa nextInt(), nextDouble(), nextLine(), next() o nextBoolean().");
                return Value.invalid();
        }
    }

    private Value literal(AstNode node) {
        String text = node.getValue();
        try {
            if (text.startsWith("\"")) return Value.known("String", unquote(text));
            if ("true".equals(text) || "false".equals(text)) return Value.known("boolean", Boolean.valueOf(text));
            if (text.indexOf('.') >= 0) return Value.known("double", Double.valueOf(text));
            return Value.known("int", Integer.valueOf(text));
        } catch (NumberFormatException exception) {
            report(node, "El literal numérico está fuera del rango admitido.",
                    "Usa un valor numérico dentro del rango del tipo.");
            return Value.invalid();
        }
    }

    private Value identifier(AstNode node) {
        SymbolEntry symbol = resolve(node.getValue());
        if (symbol == null) {
            report(node, "La variable '" + node.getValue() + "' no está declarada.",
                    "Declara la variable antes de utilizarla.");
            return Value.invalid();
        }
        if ("sin inicializar".equals(symbol.getValue())) {
            report(node, "La variable '" + node.getValue() + "' se usa sin inicializar.",
                    "Asigna un valor antes de leer la variable.");
            return Value.invalid();
        }
        if ("desconocido".equals(symbol.getValue())) return Value.unknown(symbol.getType());
        return valueFromStored(symbol.getType(), symbol.getValue());
    }

    private Value evaluateUnary(AstNode node) {
        if (node.getChildren().isEmpty()) return Value.invalid();
        Value operand = evaluate(node.getChildren().get(0));
        if (!operand.valid) return operand;
        String op = node.getValue();
        if ("!".equals(op)) {
            if (!"boolean".equals(operand.type)) return operatorError(node, "! requiere un operando boolean.");
            return operand.known ? Value.known("boolean", !(Boolean) operand.value) : Value.unknown("boolean");
        }
        if (!isNumeric(operand.type)) return operatorError(node, "El operador unario " + op + " requiere un número.");
        if (!operand.known) return Value.unknown(operand.type);
        double number = asDouble(operand.value);
        Object result = "-".equals(op) ? -number : number;
        if ("int".equals(operand.type)) result = ((Number) result).intValue();
        else if ("float".equals(operand.type)) result = ((Number) result).floatValue();
        return Value.known(operand.type, result);
    }

    private Value evaluateBinary(AstNode node) {
        // Primero determina los tipos de ambos operandos; luego aplica la regla del operador.
        if (node.getChildren().size() < 2) return Value.invalid();
        Value left = evaluate(node.getChildren().get(0));
        Value right = evaluate(node.getChildren().get(1));
        if (!left.valid || !right.valid) return Value.invalid();
        String op = node.getValue();
        if ("&&".equals(op) || "||".equals(op)) {
            if (!"boolean".equals(left.type) || !"boolean".equals(right.type))
                return operatorError(node, op + " requiere dos operandos boolean.");
            if (!left.known || !right.known) return Value.unknown("boolean");
            boolean a = (Boolean) left.value, b = (Boolean) right.value;
            return Value.known("boolean", "&&".equals(op) ? a && b : a || b);
        }
        if ("==".equals(op) || "!=".equals(op)) return equality(node, left, right);
        if ("<".equals(op) || "<=".equals(op) || ">".equals(op) || ">=".equals(op))
            return relational(node, left, right);
        if ("+".equals(op) && ("String".equals(left.type) || "String".equals(right.type))) {
            if (!left.known || !right.known) return Value.unknown("String");
            return Value.known("String", stringify(left.value) + stringify(right.value));
        }
        if (!isNumeric(left.type) || !isNumeric(right.type))
            return operatorError(node, "El operador " + op + " requiere operandos numéricos.");
        return arithmetic(node, left, right);
    }

    private Value arithmetic(AstNode node, Value left, Value right) {
        String type = wider(left.type, right.type);
        if (!left.known || !right.known) return Value.unknown(type);
        double a = asDouble(left.value), b = asDouble(right.value), result;
        switch (node.getValue()) {
            case "+": result = a + b; break;
            case "-": result = a - b; break;
            case "*": result = a * b; break;
            case "/":
                if (b == 0.0) return operatorError(node, "No se puede dividir entre cero.");
                result = a / b;
                if ("int".equals(type)) return Value.known("int", (int) (a / b));
                break;
            case "%":
                if (b == 0.0) return operatorError(node, "No se puede obtener residuo entre cero.");
                result = a % b;
                break;
            default: return Value.invalid();
        }
        if ("int".equals(type)) return Value.known(type, (int) result);
        if ("float".equals(type)) return Value.known(type, (float) result);
        return Value.known(type, result);
    }

    private Value equality(AstNode node, Value left, Value right) {
        boolean compatible = (isNumeric(left.type) && isNumeric(right.type)) || left.type.equals(right.type);
        if (!compatible) return operatorError(node, "Los operandos de " + node.getValue() + " no son compatibles.");
        if (!left.known || !right.known) return Value.unknown("boolean");
        boolean equal = isNumeric(left.type) && isNumeric(right.type)
                ? asDouble(left.value) == asDouble(right.value) : left.value.equals(right.value);
        return Value.known("boolean", "==".equals(node.getValue()) ? equal : !equal);
    }

    private Value relational(AstNode node, Value left, Value right) {
        if (!isNumeric(left.type) || !isNumeric(right.type))
            return operatorError(node, "El operador relacional requiere operandos numéricos.");
        if (!left.known || !right.known) return Value.unknown("boolean");
        double a = asDouble(left.value), b = asDouble(right.value);
        boolean result;
        switch (node.getValue()) {
            case "<": result = a < b; break;
            case "<=": result = a <= b; break;
            case ">": result = a > b; break;
            default: result = a >= b;
        }
        return Value.known("boolean", result);
    }

    private void declare(Scope scope, String name, String type, String value) {
        // Asigna direcciones didácticas consecutivas con paso fijo; no modela la memoria real de Java.
        String address = "M" + nextAddress;
        nextAddress += 4; // Celda didáctica fija de 4 bytes, no dirección real de la JVM.
        SymbolEntry entry = new SymbolEntry(name, type, value, scope.name, address);
        scope.variables.put(name, entry);
        symbols.add(entry);
    }

    private SymbolEntry resolve(String name) {
        // Busca desde el ámbito más interno hacia afuera para respetar variables locales/sombra.
        for (int i = scopes.size() - 1; i >= 0; i--) {
            SymbolEntry found = scopes.get(i).variables.get(name);
            if (found != null) return found;
        }
        return null;
    }
    private Scope currentScope() { return scopes.isEmpty() ? null : scopes.get(scopes.size() - 1); }
    private boolean isNumeric(String type) { return NUMERIC_TYPES.contains(type); }
    private String wider(String a, String b) {
        if ("double".equals(a) || "double".equals(b)) return "double";
        if ("float".equals(a) || "float".equals(b)) return "float";
        return "int";
    }
    private boolean isAssignable(String target, String source) {
        if (target.equals(source)) return true;
        if ("double".equals(target)) return "int".equals(source) || "float".equals(source);
        return "float".equals(target) && "int".equals(source);
    }
    private Object convert(Object value, String target) {
        if ("double".equals(target)) return asDouble(value);
        if ("float".equals(target)) return ((Number) value).floatValue();
        if ("int".equals(target)) return ((Number) value).intValue();
        return value;
    }
    private double asDouble(Object value) { return ((Number) value).doubleValue(); }
    private String stringify(Object value) { return String.valueOf(value); }
    private Value valueFromStored(String type, String value) {
        try {
            if ("int".equals(type)) return Value.known(type, Integer.valueOf(value));
            if ("float".equals(type)) return Value.known(type, Float.valueOf(value));
            if ("double".equals(type)) return Value.known(type, Double.valueOf(value));
            if ("boolean".equals(type)) return Value.known(type, Boolean.valueOf(value));
            return Value.known(type, value);
        } catch (NumberFormatException exception) { return Value.unknown(type); }
    }
    private String unquote(String text) {
        String body = text.substring(1, text.length() - 1);
        return body.replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t")
                .replace("\\\"", "\"").replace("\\\\", "\\");
    }
    private void requireBoolean(Value condition, AstNode node, String message) {
        if (condition.valid && !"boolean".equals(condition.type))
            report(node, message, "Compara valores o usa true/false para producir una condición booleana.");
    }
    private Value operatorError(AstNode node, String message) {
        report(node, message, "Revisa los tipos de los operandos y el operador utilizado.");
        return Value.invalid();
    }
    private void report(AstNode node, String message, String suggestion) {
        diagnostics.add(new Diagnostic(Category.SEMANTICO, node.getLine(), node.getColumn(), message, suggestion));
    }

    private static final class Scope {
        private final String name;
        @SuppressWarnings("unused") private final Scope parent;
        private final Map<String, SymbolEntry> variables = new HashMap<>();
        private Scope(String name, Scope parent) { this.name = name; this.parent = parent; }
    }
    private static final class Value {
        // Resultado temporal de evaluar una expresión: tipo, valor conocido, validez.
        // known=false significa que el tipo se conoce pero el valor depende de ejecución.
        private final String type;
        private final Object value;
        private final boolean known;
        private final boolean valid;
        private Value(String type, Object value, boolean known, boolean valid) {
            this.type = type; this.value = value; this.known = known; this.valid = valid;
        }
        private static Value known(String type, Object value) { return new Value(type, value, true, true); }
        private static Value unknown(String type) { return new Value(type, null, false, true); }
        private static Value invalid() { return new Value("?", null, false, false); }
    }
}
