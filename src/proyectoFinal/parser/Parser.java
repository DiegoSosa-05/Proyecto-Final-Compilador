package proyectoFinal.parser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import proyectoFinal.lexer.Token;
import proyectoFinal.lexer.TokenType;
import proyectoFinal.model.Diagnostic;
import proyectoFinal.model.Diagnostic.Category;

/** Parser descendente recursivo para la gramática documentada del subconjunto de Java. */
public final class Parser {
    // El parser consume los tokens en orden; current funciona como cursor de la lista.
    private final List<Token> tokens;
    private final List<Diagnostic> diagnostics = new ArrayList<>();
    private int current;

    public Parser(List<Token> tokens) {
        this.tokens = tokens == null ? Collections.<Token>emptyList() : tokens;
    }

    public ParserResult parse() {
        // parseProgram es la regla inicial de la gramática. Los errores irrecuperables
        // del esqueleto principal impiden producir una raíz confiable.
        AstNode root = null;
        try {
            root = parseProgram();
            consumeEnd();
        } catch (ParseFailure failure) {
            // El error de estructura principal impide construir un árbol completo.
        }
        return new ParserResult(root, diagnostics);
    }

    // package e import son metadatos del archivo; se consumen antes de construir la clase.
    private AstNode parseProgram() {
        // package/import son cabeceras opcionales y deben aparecer antes de la clase.
        List<AstNode> headers = new ArrayList<>();
        if (matchText("package")) headers.add(parseQualifiedDeclaration(previous(), "package", false));
        while (matchText("import")) headers.add(parseQualifiedDeclaration(previous(), "import", true));
        return parseClass(headers);
    }

    private AstNode parseQualifiedDeclaration(Token start, String keyword, boolean allowWildcard) {
        Token first = consume(TokenType.IDENTIFIER, "Se esperaba un nombre calificado después de '" + keyword + "'.",
                "Escribe el nombre del paquete o import, por ejemplo java.util.Scanner.");
        StringBuilder path = new StringBuilder(first.getLexeme());
        int segments = 1;
        boolean wildcard = false;
        while (matchText(".")) {
            if (allowWildcard && matchOperator("*")) {
                wildcard = true;
                path.append(".*");
                break;
            }
            Token segment = consume(TokenType.IDENTIFIER, "Se esperaba un nombre después de '.'.",
                    "Completa el nombre calificado o termina el import con .*.");
            path.append('.').append(segment.getLexeme());
            segments++;
        }
        consumeText(";", "Se esperaba ';' al final de " + keyword + ".",
                "Agrega ';' al final de la declaración " + keyword + ".");
        if ("import".equals(keyword)
                && (!wildcard && !Character.isUpperCase(path.charAt(path.lastIndexOf(".") + 1))
                    || wildcard && segments < 2)) {
            report(start, "El import debe nombrar una clase o terminar en .*.",
                    "Usa, por ejemplo, import java.util.Scanner; o import java.util.*;.");
            throw new ParseFailure();
        }
        return leaf("package".equals(keyword) ? "Package" : "Import", path.toString(), start);
    }

    private AstNode parseClass(List<AstNode> headers) {
        Token start = peek();
        if (matchText("public")) start = previous();
        consumeText("class", "Se esperaba 'class' al inicio de la clase.", "Agrega 'class' después del modificador public.");
        Token name = consume(TokenType.IDENTIFIER, "Se esperaba el nombre de la clase.", "Escribe un identificador después de 'class'.");
        consumeText("{", "Se esperaba '{' para iniciar la clase.", "Agrega '{' después del nombre de la clase.");
        AstNode main = parseMainMethod();
        consumeText("}", "Se esperaba '}' para cerrar la clase.", "Agrega '}' al final de la clase.");
        List<AstNode> children = new ArrayList<>(headers);
        children.add(main);
        return new AstNode("Class", name.getLexeme(), start.getLine(), start.getColumn(), children);
    }

    private AstNode parseMainMethod() {
        Token start = peek();
        // La firma se valida con recuperación: se reporta lo que falta, pero se sigue
        // leyendo hasta el cuerpo para que el semántico también pueda revisarlo.
        expectSignature("public", "Se esperaba 'public' en el método principal.",
                "Declara el punto de entrada como 'public static void main'.");
        expectSignature("static", "Se esperaba 'static' en el método principal.",
                "Agrega 'static' después de 'public'.");
        expectSignature("void", "Se esperaba 'void' en el método principal.",
                "Usa 'void' como tipo de retorno de main.");
        expectSignature("main", "Se esperaba el método 'main'.",
                "Escribe 'main' como nombre del método principal.");
        expectSignature("(", "Se esperaba '(' después de main.",
                "Agrega '(' antes de los parámetros de main.");
        expectSignature("String", "Se esperaba el tipo String del parámetro de main.",
                "Usa 'String[] nombre' como parámetro de main.");
        expectSignature("[", "Se esperaba '[' en el parámetro String[].",
                "Agrega '[]' después de String.");
        expectSignature("]", "Se esperaba ']' en el parámetro String[].",
                "Cierra los corchetes del arreglo String[].");
        if (check(TokenType.IDENTIFIER)) advance();
        else report(peek(), "Se esperaba el nombre del parámetro de main.",
                "Agrega un identificador después de String[].");
        expectSignature(")", "Se esperaba ')' después del parámetro de main.",
                "Agrega ')' para cerrar los parámetros.");
        AstNode body = parseBlock();
        return node("MainMethod", "main", start, body);
    }

    private AstNode parseBlock() {
        // Un bloque es una secuencia de sentencias entre llaves. Tras un error se intenta
        // sincronizar en el siguiente límite para seguir detectando problemas posteriores.
        Token start = consumeText("{", "Se esperaba '{' para iniciar un bloque.", "Agrega '{' antes de las sentencias del bloque.");
        List<AstNode> statements = new ArrayList<>();
        while (!checkText("}") && !isAtEnd()) {
            int before = current;
            try {
                statements.add(parseStatement());
            } catch (ParseFailure failure) {
                synchronizeStatement();
            }
            // Garantiza progreso si un error aparece justo en un token de sincronización.
            if (current == before && !isAtEnd()) advance();
        }
        consumeText("}", "Se esperaba '}' para cerrar el bloque.", "Agrega '}' al final del bloque.");
        return new AstNode("Block", "", start.getLine(), start.getColumn(), statements);
    }

    private AstNode parseStatement() {
        // El primer token determina qué producción de sentencia se intenta reconocer.
        if (checkText("{")) return parseBlock();
        if (matchText("if")) return parseIf(previous());
        if (matchText("while")) return parseWhile(previous());
        if (matchText("for")) return parseFor(previous());
        if (matchText("switch")) return parseSwitch(previous());
        if (matchText("break")) return parseBreak(previous());
        if (isType(peek())) return parseDeclaration();
        if (checkText("System")) return parsePrint();
        if (isIncrementStatement()) return parseIncrementStatement();
        if (check(TokenType.IDENTIFIER)) return parseAssignment();
        Token found = peek();
        report(found, "Se esperaba una declaración, asignación, impresión, if, while o bloque.",
                "Inicia con un tipo, variable, System.out.print/println, if, while, switch o '{'.");
        throw new ParseFailure();
    }

    private AstNode parseBreak(Token start) {
        consumeText(";", "Se esperaba ';' después de break.", "Escribe break; para terminar el case.");
        return leaf("Break", "break", start);
    }

    /** Incrementos y decrementos también son sentencias fuera del encabezado de for. */
    private boolean isIncrementStatement() {
        if (!check(TokenType.IDENTIFIER) || current + 1 >= tokens.size()) return false;
        Token next = tokens.get(current + 1);
        return next.getType() == TokenType.OPERATOR
                && ("++".equals(next.getLexeme()) || "--".equals(next.getLexeme()));
    }

    private AstNode parseIncrementStatement() {
        Token name = advance();
        Token operator = advance();
        consumeText(";", "Se esperaba ';' después de " + operator.getLexeme() + ".",
                "Agrega ';' al final de la instrucción.");
        return node("Increment", name.getLexeme(), name,
                leaf("Operator", operator.getLexeme(), operator));
    }

    private AstNode parseSwitch(Token start) {
        consumeText("(", "Se esperaba '(' después de switch.", "Escribe switch(expresión).");
        AstNode selector = parseExpression();
        consumeText(")", "Se esperaba ')' después del selector de switch.", "Cierra el selector con ')'.");
        consumeText("{", "Se esperaba '{' para iniciar switch.", "Agrega '{' antes de los case.");
        List<AstNode> children = new ArrayList<>();
        children.add(selector);
        boolean sawDefault = false;
        while (!checkText("}") && !isAtEnd()) {
            Token label;
            AstNode caseNode;
            if (matchText("case")) {
                label = previous();
                AstNode value = parseExpression();
                consumeText(":", "Se esperaba ':' después del valor case.", "Agrega ':' al final de case.");
                List<AstNode> caseChildren = new ArrayList<>();
                caseChildren.add(value);
                while (!checkText("case") && !checkText("default") && !checkText("}") && !isAtEnd()) {
                    caseChildren.add(parseStatement());
                }
                caseNode = new AstNode("Case", "case", label.getLine(), label.getColumn(), caseChildren);
            } else if (matchText("default")) {
                label = previous();
                if (sawDefault) {
                    report(label, "Un switch no puede tener más de una etiqueta default.",
                            "Deja una sola etiqueta default.");
                    throw new ParseFailure();
                }
                sawDefault = true;
                consumeText(":", "Se esperaba ':' después de default.", "Escribe default:.");
                List<AstNode> caseChildren = new ArrayList<>();
                while (!checkText("case") && !checkText("default") && !checkText("}") && !isAtEnd()) {
                    caseChildren.add(parseStatement());
                }
                caseNode = new AstNode("Case", "default", label.getLine(), label.getColumn(), caseChildren);
            } else {
                report(peek(), "Se esperaba case o default dentro de switch.",
                        "Inicia cada sección con case valor: o default:.");
                throw new ParseFailure();
            }
            children.add(caseNode);
        }
        consumeText("}", "Se esperaba '}' para cerrar switch.", "Agrega '}' al final de switch.");
        return new AstNode("Switch", "switch", start.getLine(), start.getColumn(), children);
    }

    private AstNode parseDeclaration() {
        // Reconoce tipo, una o varias variables, inicializadores opcionales y ';'.
        // Los grupos múltiples se representan como DeclarationGroup con declaraciones hijas.
        Token type = advance();
        String typeName = type.getLexeme();
        if (matchText("[")) {
            consumeText("]", "Se esperaba ']' en el tipo de arreglo.", "Escribe el tipo como int[] o String[].");
            typeName += "[]";
        }
        List<AstNode> declarations = new ArrayList<>();
        do {
            Token name = consume(TokenType.IDENTIFIER, "Se esperaba un nombre de variable después del tipo.",
                    "Agrega un identificador después de '" + type.getLexeme() + "'.");
            List<AstNode> initializer = new ArrayList<>();
            if (matchText("=")) {
                if ("Scanner".equals(typeName) && checkText("new")) {
                    initializer.add(parseScannerInitializer());
                } else if (typeName.endsWith("[]") && checkText("new")) {
                    initializer.add(parseArrayCreation(typeName.substring(0, typeName.length() - 2)));
                } else {
                    initializer.add(parseExpression());
                }
            }
            declarations.add(new AstNode("Declaration", typeName + " " + name.getLexeme(),
                    type.getLine(), type.getColumn(), initializer));
        } while (matchText(","));
        consumeText(";", "Se esperaba ';' al final de la declaración.", "Agrega ';' al final de la declaración.");
        if (declarations.size() == 1) return declarations.get(0);
        return new AstNode("DeclarationGroup", typeName, type.getLine(), type.getColumn(), declarations);
    }

    private AstNode parseArrayCreation(String elementType) {
        Token start = consumeText("new", "Se esperaba new para crear el arreglo.",
                "Usa new tipo[tamaño] para crear un arreglo.");
        consumeText(elementType, "El tipo del arreglo creado no coincide con la declaración.",
                "Usa el mismo tipo de elemento en la declaración y en new.");
        consumeText("[", "Se esperaba '[' antes del tamaño del arreglo.", "Escribe new tipo[tamaño].");
        AstNode size = parseExpression();
        consumeText("]", "Se esperaba ']' después del tamaño del arreglo.", "Cierra el tamaño con ']'.");
        return node("ArrayCreation", elementType + "[]", start, size);
    }

    private AstNode parseScannerInitializer() {
        Token start = consumeText("new", "Se esperaba 'new' para inicializar Scanner.",
                "Inicializa Scanner con new Scanner(System.in).");
        consumeText("Scanner", "Se esperaba Scanner después de new.", "Usa new Scanner(System.in).");
        consumeText("(", "Se esperaba '(' después de new Scanner.", "Escribe System.in dentro del constructor.");
        consumeText("System", "Se esperaba System.in como entrada de Scanner.", "Usa System.in como argumento.");
        consumeText(".", "Se esperaba '.' en System.in.", "Escribe System.in como argumento.");
        consumeText("in", "Se esperaba 'in' en System.in.", "Escribe System.in como argumento.");
        consumeText(")", "Se esperaba ')' para cerrar new Scanner(System.in).", "Cierra el constructor con ')'.");
        return leaf("ScannerInitializer", "new Scanner(System.in)", start);
    }

    private AstNode parseAssignment() {
        // Después del identificador puede venir una asignación normal o una asignación
        // a un elemento de arreglo con la forma nombre[índice] = expresión;.
        Token name = advance();
        if (matchText("[")) {
            AstNode index = parseExpression();
            consumeText("]", "Se esperaba ']' después del índice.", "Cierra el índice del arreglo con ']'.");
            consumeText("=", "Se esperaba '=' después del índice.", "Asigna con arreglo[índice] = valor.");
            AstNode value = parseExpression();
            consumeText(";", "Se esperaba ';' al final de la asignación.", "Agrega ';' al final de la asignación.");
            return node("ArrayAssignment", name.getLexeme(), name, index, value);
        }
        consumeText("=", "Se esperaba '=' después del nombre de variable.", "Usa '=' para asignar un valor a la variable.");
        AstNode value = checkText("new") ? parseScannerInitializer() : parseExpression();
        consumeText(";", "Se esperaba ';' al final de la asignación.", "Agrega ';' al final de la asignación.");
        return node("Assignment", name.getLexeme(), name, value);
    }

    private AstNode parsePrint() {
        Token start = advance();
        consumeText(".", "Se esperaba '.' después de System.", "Escribe System.out.println(...).");
        consumeText("out", "Se esperaba 'out' después de System.", "Escribe 'out' en System.out.println(...).");
        consumeText(".", "Se esperaba '.' después de System.out.", "Agrega '.' antes de println.");
        Token printMethod = peek();
        if (!matchText("print", "println")) {
            report(peek(), "Se esperaba print o println después de System.out.",
                    "Usa System.out.print(...) o System.out.println(...).");
            throw new ParseFailure();
        }
        consumeText("(", "Se esperaba '(' después del método de impresión.", "Agrega '(' antes del valor a imprimir.");
        List<AstNode> children = new ArrayList<>();
        if (!checkText(")")) children.add(parseExpression());
        consumeText(")", "Se esperaba ')' para cerrar la impresión.", "Agrega ')' después del valor a imprimir.");
        consumeText(";", "Se esperaba ';' después de la impresión.", "Agrega ';' al final de la instrucción.");
        return new AstNode("Print", printMethod.getLexeme(), start.getLine(), start.getColumn(), children);
    }

    private AstNode parseIf(Token start) {
        consumeText("(", "Se esperaba '(' después de if.", "Escribe la condición entre paréntesis.");
        AstNode condition = parseExpression();
        consumeText(")", "Se esperaba ')' después de la condición de if.", "Cierra la condición con ')'.");
        AstNode thenBlock = parseBlock();
        List<AstNode> children = new ArrayList<>();
        children.add(condition);
        children.add(thenBlock);
        if (matchText("else")) {
            if (matchText("if")) children.add(parseIf(previous()));
            else children.add(parseBlock());
        }
        return new AstNode("If", "if", start.getLine(), start.getColumn(), children);
    }

    private AstNode parseWhile(Token start) {
        consumeText("(", "Se esperaba '(' después de while.", "Escribe la condición entre paréntesis.");
        AstNode condition = parseExpression();
        consumeText(")", "Se esperaba ')' después de la condición de while.", "Cierra la condición con ')'.");
        AstNode body = parseBlock();
        return node("While", "while", start, condition, body);
    }

    /** Analiza el for clásico: inicializador; condición; actualización y bloque. */
    private AstNode parseFor(Token start) {
        // El AST del for conserva cuatro hijos en orden fijo: inicio, condición,
        // actualización y cuerpo. Empty representa las partes opcionales omitidas.
        consumeText("(", "Se esperaba '(' después de for.", "Escribe for(inicio; condición; actualización).");
        AstNode initializer = leaf("Empty", "", start);
        if (!checkText(";")) {
            if (isType(peek())) initializer = parseForDeclaration();
            else initializer = parseForAssignment();
        }
        consumeText(";", "Se esperaba ';' después del inicio de for.", "Separa las partes del for con ';'.");
        AstNode condition = checkText(";") ? leaf("Empty", "", peek()) : parseExpression();
        consumeText(";", "Se esperaba ';' después de la condición de for.", "Agrega el segundo ';' del for.");
        AstNode update = checkText(")") ? leaf("Empty", "", peek()) : parseForUpdate();
        consumeText(")", "Se esperaba ')' después de for.", "Cierra los encabezados del for con ')'.");
        AstNode body = parseBlock();
        return node("For", "for", start, initializer, condition, update, body);
    }

    private AstNode parseForDeclaration() {
        Token type = advance();
        Token name = consume(TokenType.IDENTIFIER, "Se esperaba una variable al inicio del for.",
                "Escribe una variable después del tipo.");
        List<AstNode> initializer = new ArrayList<>();
        if (matchText("=")) initializer.add(parseExpression());
        return new AstNode("Declaration", type.getLexeme() + " " + name.getLexeme(),
                type.getLine(), type.getColumn(), initializer);
    }

    private AstNode parseForAssignment() {
        Token name = consume(TokenType.IDENTIFIER, "Se esperaba una asignación al inicio del for.",
                "Usa una variable existente o declara una variable de control.");
        consumeText("=", "Se esperaba '=' en el inicio del for.", "Asigna el valor inicial con '='.");
        return node("Assignment", name.getLexeme(), name, parseExpression());
    }

    private AstNode parseForUpdate() {
        Token name = consume(TokenType.IDENTIFIER, "Se esperaba una variable de actualización en for.",
                "Usa variable++, variable-- o una asignación.");
        if (matchOperator("++", "--")) {
            Token operator = previous();
            return node("Increment", name.getLexeme(), name, leaf("Operator", operator.getLexeme(), operator));
        }
        consumeText("=", "Se esperaba '++', '--' o '=' en la actualización de for.",
                "Actualiza la variable de control.");
        return node("Assignment", name.getLexeme(), name, parseExpression());
    }

    // Niveles separados implementan precedencia: OR → AND → igualdad → relación →
    // suma → multiplicación → unarios → primarios. Así 2 + 3 * 4 agrupa primero 3 * 4.
    private AstNode parseExpression() { return parseOr(); }
    private AstNode parseOr() { return parseBinary(this::parseAnd, "||"); }
    private AstNode parseAnd() { return parseBinary(this::parseEquality, "&&"); }
    private AstNode parseEquality() { return parseBinary(this::parseRelational, "==", "!="); }
    private AstNode parseRelational() { return parseBinary(this::parseAdditive, "<", "<=", ">", ">="); }
    private AstNode parseAdditive() { return parseBinary(this::parseMultiplicative, "+", "-"); }
    private AstNode parseMultiplicative() { return parseBinary(this::parseUnary, "*", "/", "%"); }

    /** Construye operadores binarios asociativos a la izquierda respetando niveles de precedencia. */
    private AstNode parseBinary(ParseStep nextLevel, String... operators) {
        AstNode expression = nextLevel.parse();
        while (matchOperator(operators)) {
            Token operator = previous();
            AstNode right = nextLevel.parse();
            expression = node("Binary", operator.getLexeme(), operator, expression, right);
        }
        return expression;
    }

    private AstNode parseUnary() {
        if (matchOperator("!", "-", "+")) {
            Token operator = previous();
            return node("Unary", operator.getLexeme(), operator, parseUnary());
        }
        return parsePrimary();
    }

    private AstNode parsePrimary() {
        if (match(TokenType.INTEGER_LITERAL, TokenType.DECIMAL_LITERAL,
                TokenType.STRING_LITERAL, TokenType.BOOLEAN_LITERAL)) {
            Token literal = previous();
            return leaf("Literal", literal.getLexeme(), literal);
        }
        if (match(TokenType.IDENTIFIER)) {
            Token identifier = previous();
            if (matchText("[")) {
                AstNode index = parseExpression();
                consumeText("]", "Se esperaba ']' después del índice.", "Cierra el índice del arreglo con ']'.");
                return node("ArrayAccess", identifier.getLexeme(), identifier, index);
            }
            if (matchText(".")) {
                Token member = consume(TokenType.IDENTIFIER, "Se esperaba un método de Scanner después de '.'.",
                        "Usa nextInt(), nextDouble(), nextLine(), next() o nextBoolean().");
                consumeText("(", "Se esperaba '(' después del método de Scanner.", "Agrega paréntesis a la llamada.");
                consumeText(")", "Se esperaba ')' después del método de Scanner.", "Cierra la llamada con ')'.");
                return leaf("ScannerRead", identifier.getLexeme() + "." + member.getLexeme(), identifier);
            }
            return leaf("Identifier", identifier.getLexeme(), identifier);
        }
        if (matchText("(")) {
            Token open = previous();
            AstNode expression = parseExpression();
            consumeText(")", "Se esperaba ')' para cerrar la expresión.", "Agrega ')' al final de la expresión entre paréntesis.");
            return node("Grouping", "", open, expression);
        }
        Token found = peek();
        report(found, "Se esperaba un literal, identificador o expresión entre paréntesis.",
                "Agrega un valor válido en esta posición de la expresión.");
        throw new ParseFailure();
    }

    private void synchronizeStatement() {
        // Recuperación sintáctica: avanza hasta ';', una llave o un inicio plausible
        // de sentencia para no detener todo el análisis ante el primer error.
        // Avanza hasta un límite de sentencia sin consumir la llave que cierra el bloque.
        while (!isAtEnd() && !checkText("}")) {
            if (previousOrCurrentIs(";")) return;
            if (checkText("if") || checkText("while") || isType(peek())
                    || checkText("System") || check(TokenType.IDENTIFIER) || checkText("{")) return;
            advance();
        }
    }

    private boolean previousOrCurrentIs(String text) {
        if (current > 0 && previous().getLexeme().equals(text)) return true;
        if (checkText(text)) { advance(); return true; }
        return false;
    }

    private void consumeEnd() {
        if (!isAtEnd()) {
            Token extra = peek();
            report(extra, "Hay contenido después del cierre de la clase.",
                    "Elimina el contenido extra o inclúyelo dentro de la clase.");
        }
    }

    private boolean isType(Token token) {
        String lexeme = token.getLexeme();
        return lexeme.equals("Scanner")
                || (token.getType() == TokenType.KEYWORD
                && (lexeme.equals("int") || lexeme.equals("double")
                || lexeme.equals("float") || lexeme.equals("boolean") || lexeme.equals("String")));
    }

    private Token consumeText(String text, String description, String suggestion) {
        if (checkText(text)) return advance();
        report(peek(), description, suggestion);
        throw new ParseFailure();
    }

    /** Valida un token de la firma sin abortar: permite seguir analizando el cuerpo de main. */
    private void expectSignature(String text, String description, String suggestion) {
        if (matchText(text)) return;
        report(peek(), description, suggestion);
    }

    private Token consume(TokenType type, String description, String suggestion) {
        if (check(type)) return advance();
        report(peek(), description, suggestion);
        throw new ParseFailure();
    }

    private boolean matchText(String... texts) {
        for (String text : texts) if (checkText(text)) { advance(); return true; }
        return false;
    }

    private boolean matchOperator(String... operators) {
        if (peek().getType() != TokenType.OPERATOR) return false;
        return matchText(operators);
    }

    private boolean match(TokenType... types) {
        for (TokenType type : types) if (check(type)) { advance(); return true; }
        return false;
    }

    private boolean checkText(String text) { return !isAtEnd() && peek().getLexeme().equals(text); }
    private boolean check(TokenType type) { return !isAtEnd() && peek().getType() == type; }
    private Token advance() { if (!isAtEnd()) current++; return previous(); }
    private boolean isAtEnd() { return peek().getType() == TokenType.EOF; }
    private Token peek() {
        if (tokens.isEmpty()) return new Token(TokenType.EOF, "", 1, 1);
        return tokens.get(Math.min(current, tokens.size() - 1));
    }
    private Token previous() { return tokens.get(Math.max(0, Math.min(current - 1, tokens.size() - 1))); }

    private AstNode leaf(String kind, String value, Token token) {
        return new AstNode(kind, value, token.getLine(), token.getColumn(), Collections.<AstNode>emptyList());
    }
    private AstNode node(String kind, String value, Token token, AstNode... children) {
        List<AstNode> list = new ArrayList<>();
        Collections.addAll(list, children);
        return new AstNode(kind, value, token.getLine(), token.getColumn(), list);
    }
    private void report(Token token, String description, String suggestion) {
        diagnostics.add(new Diagnostic(Category.SINTACTICO, token.getLine(), token.getColumn(), description, suggestion));
    }

    private interface ParseStep { AstNode parse(); }
    private static final class ParseFailure extends RuntimeException { private static final long serialVersionUID = 1L; }
}
