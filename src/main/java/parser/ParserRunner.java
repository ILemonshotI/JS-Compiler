package parser;

import lexer.JSLexer;
import org.antlr.v4.runtime.BailErrorStrategy;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.atn.ATN;
import org.antlr.v4.runtime.atn.ATNConfigSet;
import org.antlr.v4.runtime.atn.ParserATNSimulator;
import org.antlr.v4.runtime.misc.ParseCancellationException;
import org.antlr.v4.runtime.tree.ParseTreeWalker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Runs the lexer then the parser, and returns the parse tree or the errors as text.
 */
public class ParserRunner {

    /** tree is null when there are lexical or syntax errors. */
    record Result(JSParser.ProgramContext tree, List<SourceError> lexicalErrors, List<SourceError> syntaxErrors) { }

    public static String run(CharStream input) {
        Result result = parse(input);

        if (!result.lexicalErrors().isEmpty()) {
            return errorList("Lexical Errors", result.lexicalErrors());
        }
        if (!result.syntaxErrors().isEmpty()) {
            return errorList("Syntax Errors", result.syntaxErrors());
        }
        return "--- Parse Tree ---\n" + TreePrinter.print(result.tree()) + errorList("Syntax Errors", List.of());
    }

    static Result parse(CharStream input) {
        List<SourceError> lexicalErrors = new ArrayList<>();
        JSLexer lexer = new JSLexer(input);
        lexer.removeErrorListeners();
        lexer.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                    int line, int column, String msg, RecognitionException e) {
                lexicalErrors.add(new SourceError(line, column + 1, msg));
            }
        });

        CommonTokenStream tokens = new CommonTokenStream(lexer);
        tokens.fill();
        if (!lexicalErrors.isEmpty()) {
            // with broken tokens the parser would only report false errors
            lexicalErrors.sort(Comparator.comparingInt(SourceError::line).thenComparingInt(SourceError::column));
            return new Result(null, lexicalErrors, List.of());
        }

        // stop at the first syntax error like JS engines do, the ones after it are usually false
        JSParser parser = new JSParser(tokens);
        parser.removeErrorListeners();
        parser.setErrorHandler(new BailErrorStrategy());
        parser.setInterpreter(new ExactErrorPosition(parser));

        JSParser.ProgramContext tree;
        try {
            tree = parser.program();
        } catch (ParseCancellationException e) {
            SourceError error = SyntaxErrorMessage.from(parser, (RecognitionException) e.getCause());
            return new Result(null, lexicalErrors, List.of(error));
        }

        EarlyErrors checks = new EarlyErrors();
        ParseTreeWalker.DEFAULT.walk(checks, tree);
        return new Result(checks.errors().isEmpty() ? tree : null, lexicalErrors, checks.errors());
    }

    // when lookahead hits an error, ANTLR may go on with a shorter match and report the error too early:
    // "f(a" would complain about "(" instead of the end of the file. INVALID turns that off
    private static class ExactErrorPosition extends ParserATNSimulator {
        ExactErrorPosition(JSParser parser) {
            super(parser, parser.getATN(), parser.getInterpreter().decisionToDFA,
                    parser.getInterpreter().getSharedContextCache());
        }

        @Override
        protected int getSynValidOrSemInvalidAltThatFinishedDecisionEntryRule(ATNConfigSet configs,
                                                                             ParserRuleContext outerContext) {
            return ATN.INVALID_ALT_NUMBER;
        }
    }

    private static String errorList(String title, List<SourceError> errors) {
        StringBuilder out = new StringBuilder("--- " + title + ": " + errors.size() + " ---\n");
        for (SourceError e : errors) out.append(e).append("\n");
        return out.toString();
    }
}
