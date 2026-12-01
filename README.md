# Compilador educativo

El compilador analiza un subconjunto de Java mediante lexer, parser descendente recursivo y analizador semántico implementados en el proyecto. `javac` se usa únicamente para compilar el propio programa.

## Organización

- `lexer`: tokens y análisis léxico con ubicación de línea y columna.
- `parser`: gramática, parser y árboles de derivación/sintaxis.
- `semantic`: tipos, ámbitos, tabla de símbolos, direcciones simuladas y árboles de expresiones.
- `model`: diagnósticos y resultados compartidos.
- `app` y `ui`: coordinación e interfaz Swing.

## Sintaxis cubierta

El lenguaje reconocido incluye una clase con `main`, `package` e `import`, tipos `int`, `double`, `float`, `boolean`, `String` y `Scanner`; declaraciones simples y múltiples; asignación; `print`/`println`; `if/else`; `while`; `for` clásico; `switch/case/default/break`; expresiones con precedencia; y arreglos unidimensionales.

El `for` acepta inicialización por declaración o asignación, condición booleana opcional y actualización por asignación, `++` o `--`. Las sentencias `variable++;` y `variable--;` también son válidas fuera del `for`. Los arreglos aceptan declaraciones como `int[] datos`, creación con `new int[tamaño]`, lectura con `datos[indice]` y asignación con `datos[indice] = valor`. Se comprueba que el índice sea `int` y que el valor sea compatible con el tipo de elemento.

Si falta algún elemento de la firma de `main` (por ejemplo `static`), se reporta el error sintáctico correspondiente pero se continúa analizando el cuerpo, para que los errores semánticos del código no queden ocultos hasta corregir la firma.

No se implementan arreglos multidimensionales, inicializadores literales como `{1, 2}`, llamadas arbitrarias ni comprobación estática de límites del arreglo. Es un subconjunto educativo, no un reemplazo de `javac`.

## Ejecución

Compila los fuentes a `bin` y ejecuta `java -cp bin proyectoFinal.app.Main` desde la carpeta del proyecto. La interfaz permite analizar el código y consultar tokens, diagnósticos con línea/columna/sugerencia, árboles y tablas.