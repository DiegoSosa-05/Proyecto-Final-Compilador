package proyectoFinal.lexer;

/** Categorías de tokens reconocidas por el analizador léxico. */
public enum TokenType {
    // Categorías generales; el lexema concreto se almacena aparte en Token.
    KEYWORD,
    IDENTIFIER,
    INTEGER_LITERAL,
    DECIMAL_LITERAL,
    STRING_LITERAL,
    BOOLEAN_LITERAL,
    OPERATOR,
    DELIMITER,
    EOF
}
