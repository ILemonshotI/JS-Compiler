package parser;

import lexer.JSLexer;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.atn.ATNConfigSet;
import org.antlr.v4.runtime.atn.PredictionMode;
import org.antlr.v4.runtime.dfa.DFA;
import org.antlr.v4.runtime.tree.ParseTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ParserTest {

    // the right column shows how the tree groups the operands
    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {
        // the table in the assignment
        "a.b[0](1).c          # (((a.b)[0])(1)).c",
        "a.b++                # (a.b)++",
        "a && !b              # a&&(!b)",
        "typeof a.b           # typeof(a.b)",
        "2 ** 3 ** 2          # 2**(3**2)",
        "8 / 4 / 2            # (8/4)/2",
        "10 - 4 - 3           # (10-4)-3",
        "1 + 2 * 3            # 1+(2*3)",
        "1 * 2 + 3            # (1*2)+3",
        "a < b == c > d       # (a<b)==(c>d)",
        "a && b && c          # (a&&b)&&c",
        "a || b && c          # a||(b&&c)",
        "a ? 1 : b ? 2 : 3    # a?1:(b?2:3)",
        "a = b = 3            # a=(b=3)",
        "a += b -= c          # a+=(b-=c)",
        // the rest of JS
        "a ? b : c = d        # a?b:(c=d)",
        "a = b ? c : d        # a=(b?c:d)",
        "a | b ^ c & d        # a|(b^(c&d))",
        "a << 1 + 2           # a<<(1+2)",
        "2 ** -1              # 2**(-1)",
        "-a * b               # (-a)*b",
        "a - -b               # a-(-b)",
        "a ?? b ?? c          # (a??b)??c",
        "x => y => x + y      # x=>(y=>(x+y))",
        "a = x => x ? 1 : 2   # a=(x=>(x?1:2))",
        "new a.b(c).d         # (newa.b(c)).d",
    })
    void precedence(String code, String expected) {
        assertEquals(expected, group(tree(code).sourceElement(0).statementListItem().statement()
                .expressionStatement().expressionSequence().expression(0), true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "(function () {})()", "(function () {}())", "(() => {})()", "(async () => { await x })()",
        "async x => await x", "async (a, { b } = {}) => {}", "x = async function () {}", "async(1)",
        "function* g() { const x = yield y; yield\n z }", "for await (const x of y) {}",
        "a => ({ a: 1 })", "({ a = 1 } = b)", "[a.b, ...c] = d", "for ([a, b] of c) ;",
        "({ get, set: 1, if: 2, get a() { return 1 } }).if", "a?.b?.[0]?.(1)", "a?.5:1",
        "`a${{ b: `c${d}` }.b}e`", "tag`x${1}`", "new new X()()", "[, 1, , 2, ]", "f(a, ...b, )",
        "function f() { return\n 1 }", "a\n++b", "const f = () => {}\n(function () {})()", "{ a }", "{}", "",
        "if (a) if (b) c; else d; else e", "class A { static() {} static static = 1; static { a } get = 1 }",
        "let { a, b: [c, ...d], ...e } = f", "import a, * as b from 'c'", "export default (a, b) => a",
    })
    void validPrograms(String code) {
        tree(code);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {
        "let = 5;                  # 1:5 Unexpected token '=', expected a name",
        "if (x { }                 # 1:7 Unexpected token '{', expected ')'",
        "let x = ;                 # 1:9 Unexpected token ';', expected an expression",
        "let x = 5 6               # 1:11 Unexpected token '6', expected ';' or a new line",
        "f(a                       # 1:4 Unexpected end of input, expected ')'",
        "[1, 2                     # 1:6 Unexpected end of input, expected ']'",
        "function f() { a          # 1:17 Unexpected end of input, expected '}'",
        "a ? b                     # 1:6 Unexpected end of input, expected ':'",
        "class A { b() { super; } }  # 1:22 Unexpected token ';', expected '(', '.' or '[' after 'super'",
        "f(super)                  # 1:8 Unexpected token ')', expected '(', '.' or '[' after 'super'",
        "if (a) b; else c; else d  # 1:19 Unexpected token 'else'",
        "function () { }           # 1:1 A function statement needs a name and can't be called directly, use (function ...)",
        "if (a) let b = 1          # 1:8 A declaration can't be the body of a statement, put it inside { }",
        "{ a: 1, b: 2 }            # 1:1 '{' starts a block here, to write an object use ({ ... })",
        "5 = x                     # 1:1 Invalid left-hand side in assignment",
        "a + b = c                 # 1:1 Invalid left-hand side in assignment",
        "[...a, b] = c             # 1:1 Invalid left-hand side in assignment",
        "5++                       # 1:1 Invalid left-hand side expression in postfix operation",
        "for (5 of a) ;            # 1:6 Invalid left-hand side in for-loop",
        "({ a = 1 })               # 1:6 Unexpected token '=', object literals use ':'",
        "-2 ** 2                   # 1:1 Unary operator before '**' needs parentheses, write (-a) ** b or -(a ** b)",
        "a ?? b || c               # 1:3 '??' can't be mixed with '||' or '&&' without parentheses",
        "1 + x => x                # 1:7 Arrow function needs parentheses here",
        "const a;                  # 1:7 Missing initializer in const declaration",
        "return 1                  # 1:1 'return' outside of a function",
        "while (a) (() => { break })  # 1:20 'break' outside of a loop or switch",
        "a: for (;;) break b       # 1:19 Undefined label 'b'",
        "function f() { await a }  # 1:16 'await' is only allowed inside an async function",
        "function f() { yield a }  # 1:16 'yield' is only allowed inside a generator function",
    })
    void syntaxErrors(String code, String expected) {
        ParserRunner.Result result = ParserRunner.parse(CharStreams.fromString(code));
        assertEquals(List.of("Error at " + expected), result.syntaxErrors().stream().map(SourceError::toString).toList());
    }

    @Test
    void lexicalErrorsStopTheParser() {
        ParserRunner.Result result = ParserRunner.parse(CharStreams.fromString("let a = 3 @ 4; let = 5;"));
        assertEquals(List.of("Error at 1:11 Invalid or unexpected token '@'"),
                result.lexicalErrors().stream().map(SourceError::toString).toList());
        assertEquals(List.of(), result.syntaxErrors());
    }

    // ANTLR picks a tree silently when the grammar is ambiguous, so ask it to report every case.
    // Only operators are checked. Some other places are ambiguous on purpose and the order of the
    // alternatives decides:  () => {}  is a block not an object, "static x" is one class member not two
    @Test
    void operatorsAreNotAmbiguous() throws IOException {
        JSParser parser = new JSParser(new CommonTokenStream(new JSLexer(
                CharStreams.fromPath(Paths.get("tests", "parser", "precedence.js")))));
        List<String> found = new ArrayList<>();
        parser.removeErrorListeners();
        parser.addErrorListener(new BaseErrorListener() {
            @Override
            public void reportAmbiguity(Parser p, DFA dfa, int start, int stop, boolean exact,
                                        BitSet alts, ATNConfigSet configs) {
                found.add(p.getRuleNames()[dfa.atnStartState.ruleIndex] + " " + alts + " at line "
                        + p.getTokenStream().get(start).getLine() + ": "
                        + p.getTokenStream().getText(p.getTokenStream().get(start), p.getTokenStream().get(stop)));
            }
        });
        parser.getInterpreter().setPredictionMode(PredictionMode.LL_EXACT_AMBIG_DETECTION);
        parser.program();
        assertEquals(List.of(), found);
    }

    private static JSParser.ProgramContext tree(String code) {
        ParserRunner.Result result = ParserRunner.parse(CharStreams.fromString(code));
        assertNotNull(result.tree(), () -> "errors: " + result.lexicalErrors() + result.syntaxErrors());
        return result.tree();
    }

    // text of the tree with parentheses around every inner operator
    private static String group(ParseTree node, boolean outermost) {
        if (node.getChildCount() == 0) return node.getText();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < node.getChildCount(); i++) text.append(group(node.getChild(i), false));
        boolean operator = node instanceof JSParser.ExpressionContext && !(node instanceof JSParser.PrimaryExpressionContext);
        boolean isNew = node instanceof JSParser.NewExpressionContext;
        return (operator || isNew) && !outermost ? "(" + text + ")" : text.toString();
    }
}
