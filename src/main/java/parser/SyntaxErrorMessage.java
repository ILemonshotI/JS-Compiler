package parser;

import org.antlr.v4.runtime.NoViableAltException;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.RuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.atn.ATNConfig;
import org.antlr.v4.runtime.atn.Transition;
import org.antlr.v4.runtime.misc.IntervalSet;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Turns ANTLR's exception into a message like:  Unexpected token '{', expected ')'
 */
class SyntaxErrorMessage {

    static SourceError from(JSParser parser, RecognitionException e) {
        Token token = e.getOffendingToken();
        String message = badStatementStart(e, token);
        if (message == null) {
            // "super" was read, but what comes after it doesn't fit (superAccessAhead)
            boolean afterSuper = e.getCtx() instanceof JSParser.PrimaryContext p && p.SUPER() != null;
            message = "Unexpected " + describe(token)
                    + (afterSuper ? ", expected '(', '.' or '[' after 'super'" : hint(parser, token, expectedTokens(parser, e)));
        }
        return SourceError.at(token, message);
    }

    // the tokens are fine, but a statement can't start this way
    private static String badStatementStart(RecognitionException e, Token token) {
        if (!failedAtStart(e)) return null;
        RuleContext ctx = e.getCtx();

        if (token.getType() == JSParser.OPEN_BRACE
                && (ctx instanceof JSParser.StatementContext || ctx instanceof JSParser.StatementListItemContext)) {
            return "'{' starts a block here, to write an object use ({ ... })";
        }
        if (ctx instanceof JSParser.StatementListItemContext) {
            switch (token.getType()) {
                case JSParser.FUNCTION:
                case JSParser.ASYNC:
                    return "A function statement needs a name and can't be called directly, use (function ...)";
                case JSParser.CLASS:
                    return "A class statement needs a name";
                default:
            }
        }
        if (ctx instanceof JSParser.StatementContext) {
            switch (token.getType()) {
                case JSParser.FUNCTION:
                case JSParser.ASYNC:
                case JSParser.CLASS:
                case JSParser.LET:
                case JSParser.CONST:
                    return "A declaration can't be the body of a statement, put it inside { }";
                default:
            }
        }
        return null;
    }

    private static boolean failedAtStart(RecognitionException e) {
        return e instanceof NoViableAltException n && n.getStartToken() == n.getOffendingToken();
    }

    private static String describe(Token token) {
        switch (token.getType()) {
            case Token.EOF:           return "end of input";
            case JSParser.IDENTIFIER: return "identifier '" + token.getText() + "'";
            case JSParser.STRING:     return "string " + token.getText();
            default:                  return "token '" + token.getText() + "'";
        }
    }

    // the set can have 60 tokens, so only mention the one that helps
    private static String hint(JSParser parser, Token token, IntervalSet expected) {
        // "%" can only come after a complete expression
        boolean afterExpression = expected.contains(JSParser.PERCENT);
        boolean statementStart = expected.contains(JSParser.WHILE) && !afterExpression;

        int closer = openBracketBefore(parser, token);
        boolean closerFits = closer != Token.INVALID_TYPE && expected.contains(closer);

        if (closerFits && token.getType() == Token.EOF) return expectedText(closer);
        if (expected.contains(JSParser.INTEGER) && !afterExpression && !statementStart) return ", expected an expression";
        if (expected.contains(JSParser.SEMICOLON) && !statementStart) return ", expected ';' or a new line";
        if (closerFits && !statementStart) return expectedText(closer);
        if (expected.contains(JSParser.COLON)) return expectedText(JSParser.COLON);
        // ASYNC is also a name, an IDENTIFIER alone is a word like "of" or "from"
        if (expected.contains(JSParser.ASYNC) && !statementStart) return ", expected a name";
        if (expected.size() == 1 && !expected.contains(JSParser.IDENTIFIER)) return expectedText(expected.getMinElement());
        return "";
    }

    private static String expectedText(int type) {
        return ", expected " + (type == JSParser.TEMPLATE_EXPR_END ? "'}'" : JSParser.VOCABULARY.getDisplayName(type));
    }

    // the bracket that should close the last one still open before the token
    private static int openBracketBefore(JSParser parser, Token token) {
        Deque<Integer> closers = new ArrayDeque<>();
        for (int i = 0; i < token.getTokenIndex(); i++) {
            switch (parser.getInputStream().get(i).getType()) {
                case JSParser.OPEN_PAREN:          closers.push(JSParser.CLOSE_PAREN); break;
                case JSParser.OPEN_BRACKET:        closers.push(JSParser.CLOSE_BRACKET); break;
                case JSParser.OPEN_BRACE:          closers.push(JSParser.CLOSE_BRACE); break;
                case JSParser.TEMPLATE_EXPR_START: closers.push(JSParser.TEMPLATE_EXPR_END); break;
                case JSParser.CLOSE_PAREN:
                case JSParser.CLOSE_BRACKET:
                case JSParser.CLOSE_BRACE:
                case JSParser.TEMPLATE_EXPR_END:   closers.poll(); break;
                default:
            }
        }
        return closers.isEmpty() ? Token.INVALID_TYPE : closers.peek();
    }

    private static IntervalSet expectedTokens(JSParser parser, RecognitionException e) {
        boolean lookedAhead = e instanceof NoViableAltException n && n.getDeadEndConfigs() != null && !failedAtStart(e);
        if (!lookedAhead) return e.getExpectedTokens();

        // ANTLR got stuck some tokens later: collect what each path it tried was waiting for
        IntervalSet expected = new IntervalSet();
        for (ATNConfig config : ((NoViableAltException) e).getDeadEndConfigs()) {
            for (Transition t : config.state.getTransitions()) {
                if (t.label() != null) expected.addAll(t.label());
            }
        }
        return expected;
    }
}
