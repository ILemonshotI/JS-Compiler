# JS Compiler, parts 1 and 2: lexer and parser

ANTLR4 lexer and parser for JavaScript (ES2025), written in Java and built with Maven.
Part 1 turns the code into tokens. Part 2 turns the tokens into a parse tree, or reports a syntax error.
The full explanation for the team (how it works, who does what) is in the shared doc.
This file is only the quick version.

## Open it

IntelliJ: **File > Open**, pick the `JsCompiler` folder (or `pom.xml`), and choose **Open as Project**.
IntelliJ downloads ANTLR and JUnit by itself the first time, which needs internet.

**First time only:** after the import finishes, open the Maven panel (the "m" on the right edge) and click
**Reload All Maven Projects** (the circular arrows). If you skip this, IntelliJ says `cannot find symbol JSLexer`,
because the generated lexer folder didn't exist yet when the project was first scanned.

## Run it

The run configurations are already in the dropdown at the top right:

| Configuration | What it does |
|---|---|
| `Lexer: all special cases` | lexes `tests/all_special_cases.js` |
| `Lexer: errors` | lexes the files that contain mistakes, so you can see the error list |
| `Lexer: my_test.js` | lexes `my_test.js`, a scratch file for your own experiments |
| `Parser: precedence` | parse trees for every row of the precedence table |
| `Parser: statements and functions` | parse trees for the other sample files |
| `Parser: errors` | programs with syntax errors |
| `Parser: type code yourself` | type or paste code, `END` parses it, `QUIT` stops |
| `All tests (mvn test)` | checks every sample file against its expected output, and runs `ParserTest` |

From a terminal (only if you have Maven installed):

```
mvn test
mvn compile exec:java -Dexec.args="tests/errors.js"
mvn compile exec:java -Dexec.mainClass=parser.Main -Dexec.args="tests/parser/precedence.js"
```

## Layout

```
src/main/antlr4/lexer/JSLexer.g4     the grammar (token rules)
src/main/java/lexer/JSLexerBase.java helper code the grammar calls (templates, regex, errors)
src/main/java/lexer/LexerRunner.java prints tokens + errors in the required format
src/main/java/lexer/Main.java        entry point
tests/*.js                           lexer test inputs
tests/expected/*.txt                 the output we checked by hand

src/main/antlr4/parser/JSParser.g4            the parser grammar
src/main/java/parser/JSParserBase.java        checks the grammar calls (line breaks, missing ";", of/get/set)
src/main/java/parser/ParserRunner.java        runs lexer + parser, returns the tree or the errors
src/main/java/parser/TreePrinter.java         prints the parse tree
src/main/java/parser/SyntaxErrorMessage.java  turns ANTLR's exceptions into readable messages
src/main/java/parser/EarlyErrors.java         errors the grammar can't describe, like  5 = x
src/main/java/parser/Main.java                entry point
tests/parser/*.js, tests/parser/expected/     parser test inputs and expected output

src/test/java/lexer/ExpectedOutputTest.java   compares all sample files with their expected output
src/test/java/parser/ParserTest.java          precedence, valid programs, error messages, ambiguity
```

## How the parser works

- **Precedence**: one left recursive `expression` rule. The order of its alternatives is the precedence table,
  strongest first. `**`, `?:` and assignment are `<assoc=right>`, everything else is left.
- **`?:` and `=` share one level**, like in the MDN table, because `a ? b : c = d` means `a ? b : (c = d)`.
- **Missing semicolons** are accepted where JS accepts them: before a line break, before `}` and at the end of the file.
- **Errors**: lexical errors stop the parser. After that only the first syntax error is reported, like in Node,
  because the ones after it are usually false. If the structure is fine, `EarlyErrors` reports all the rule violations it finds.
- **Not supported**: a `#!` first line, `#x in obj`, and import attributes (`with { type: "json" }`).
  A regex right after `)` or `}`, like `if (a) /x/.test(b)`, is an error because the lexer reads that `/` as divide.

## After changing the grammar

1. Run `All tests (mvn test)`.
2. A red test means the output changed. Read the diff and decide whether that was the change you wanted.
3. If it was, regenerate the expected file with `Main --save tests/that_file.js` (`parser.Main` for `tests/parser`).
   Check it again before you commit.
