package parser;

import java.io.IOException;
import java.nio.file.Paths;

/**
 * Same options as lexer.Main, but prints the parse tree or the syntax errors.
 *
 * Main                   -> parses tests/parser/precedence.js
 * Main a.js b.js         -> parses the given files
 * Main --save file.js    -> also saves the output to tests/parser/expected/file.txt
 * Main --type            -> type or paste code in the console, END parses it, QUIT stops
 */
public class Main {

    public static void main(String[] args) throws IOException {
        lexer.Main.run(args, "tests/parser/precedence.js",
                Paths.get("tests", "parser", "expected"), ParserRunner::run);
    }
}
