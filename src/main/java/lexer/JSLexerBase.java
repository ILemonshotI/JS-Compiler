package lexer;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.Token;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Code the grammar calls: brace counting in templates, regex vs divide,
 * and error reporting.
 */
public abstract class JSLexerBase extends Lexer {

    // one counter per open "${", counts the "{" opened inside it
    private final Deque<Integer> templateBraces = new ArrayDeque<>();

    // backtick positions, for the unterminated template error
    private final Deque<int[]> templateStarts = new ArrayDeque<>();

    // last real token, used by regexAllowed()
    private Token lastToken = null;

    private boolean reportedEofErrors = false;

    protected JSLexerBase(CharStream input) {
        super(input);
    }

    protected void onTemplateStart() {
        // getLine() is already past the backtick here, use the token start
        templateStarts.push(new int[] { _tokenStartLine, _tokenStartCharPositionInLine });
    }

    protected void onTemplateEnd() {
        if (!templateStarts.isEmpty()) templateStarts.pop();
    }

    protected void onTemplateExprStart() {
        templateBraces.push(0);
    }

    protected void onOpenBrace() {
        if (!templateBraces.isEmpty()) {
            templateBraces.push(templateBraces.pop() + 1);
        }
    }

    protected void onCloseBrace() {
        if (templateBraces.isEmpty()) return;

        int open = templateBraces.pop();
        if (open == 0) {
            // closes the ${, back to template text
            setType(JSLexer.TEMPLATE_EXPR_END);
            popMode();
        } else {
            templateBraces.push(open - 1);
        }
    }

    // after a value "/" is divide (a / b), otherwise it's a regex (x = /ab/).
    // not perfect since "}" can end a block or an object
    protected boolean regexAllowed() {
        if (lastToken == null) return true;

        switch (lastToken.getType()) {
            case JSLexer.IDENTIFIER:
            case JSLexer.PRIVATE_IDENTIFIER:
            case JSLexer.NULL_LITERAL:
            case JSLexer.BOOLEAN:
            case JSLexer.THIS:
            case JSLexer.SUPER:
            case JSLexer.INTEGER:
            case JSLexer.FLOAT:
            case JSLexer.HEX_NUMBER:
            case JSLexer.OCTAL_NUMBER:
            case JSLexer.BINARY_NUMBER:
            case JSLexer.BIGINT:
            case JSLexer.STRING:
            case JSLexer.TEMPLATE_END:
            case JSLexer.REGEX_LITERAL:
            case JSLexer.CLOSE_PAREN:
            case JSLexer.CLOSE_BRACKET:
            case JSLexer.CLOSE_BRACE:
            case JSLexer.PLUS_PLUS:
            case JSLexer.MINUS_MINUS:
                return false;
            default:
                return true;
        }
    }

    @Override
    public Token nextToken() {
        Token t = super.nextToken();

        if (t.getChannel() == JSLexer.ERRORS) {
            report(t.getLine(), t.getCharPositionInLine(), messageFor(t));
        } else if (t.getChannel() == Token.DEFAULT_CHANNEL && t.getType() != Token.EOF) {
            lastToken = t;
        }

        if (t.getType() == Token.EOF && !reportedEofErrors) {
            reportedEofErrors = true;
            // file ended inside a template, report at the outermost backtick
            if (!templateStarts.isEmpty()) {
                int[] pos = templateStarts.peekLast();
                report(pos[0], pos[1], "Unterminated template literal");
            }
        }
        return t;
    }

    private String messageFor(Token t) {
        String text = t.getText();
        switch (t.getType()) {
            case JSLexer.UNTERMINATED_STRING:
                return "Invalid or unexpected token (unterminated string literal)";
            case JSLexer.INVALID_ESCAPE_STRING:
                return "Invalid escape sequence in string literal";
            case JSLexer.UNTERMINATED_COMMENT:
                return "Unterminated multi-line comment";
            case JSLexer.INVALID_NUMBER:
                return "Invalid or unexpected token (malformed number '" + text + "')";
            default:
                return "Invalid or unexpected token '" + text + "'";
        }
    }

    private void report(int line, int column, String message) {
        getErrorListenerDispatch().syntaxError(this, null, line, column, message, null);
    }

    @Override
    public void reset() {
        super.reset();
        templateBraces.clear();
        templateStarts.clear();
        lastToken = null;
        reportedEofErrors = false;
    }
}
