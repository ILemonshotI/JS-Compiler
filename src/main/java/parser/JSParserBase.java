package parser;

import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.TokenStream;
import org.antlr.v4.runtime.misc.Interval;

/**
 * The checks the grammar calls. They only look at the tokens around the current one.
 */
public abstract class JSParserBase extends Parser {

    // index of the "}" that closed the last  () => { ... }
    private int arrowBodyEnd = -1;

    protected JSParserBase(TokenStream input) {
        super(input);
    }

    // JS adds the missing ";" before "}", at the end of the file, or at a line break
    protected boolean canInsertSemicolon() {
        int next = _input.LA(1);
        return next == JSParser.CLOSE_BRACE || next == Token.EOF || newlineBefore();
    }

    protected boolean newlineBefore() {
        return newlineBetween(_input.LT(-1), _input.LT(1));
    }

    protected boolean newlineAfter() {
        return newlineBetween(_input.LT(1), _input.LT(2));
    }

    // the lexer skips line breaks, so look for one in the source text between the two tokens
    private static boolean newlineBetween(Token left, Token right) {
        if (left == null || right.getType() == Token.EOF) return true;
        int from = left.getStopIndex() + 1;
        int to = right.getStartIndex() - 1;
        if (from > to) return false;
        String gap = left.getInputStream().getText(Interval.of(from, to));
        return gap.chars().anyMatch(c -> c == '\n' || c == '\r' || c == '\u2028' || c == '\u2029');
    }

    // of / get / set / from / as are normal identifiers for the lexer
    protected boolean isWord(String word) {
        return _input.LT(1).getText().equals(word);
    }

    protected boolean canStartExpressionStatement() {
        return !braceAhead() && !functionOrClassAhead();
    }

    protected boolean functionOrClassAhead() {
        int next = _input.LA(1);
        return next == JSParser.FUNCTION
            || next == JSParser.CLASS
            || (next == JSParser.ASYNC && _input.LA(2) == JSParser.FUNCTION);
    }

    // async x => ...   async (...) => ...     otherwise "async" is a normal name
    protected boolean asyncArrowAhead() {
        if (_input.LA(1) != JSParser.ASYNC) return false;
        int i = 2;
        if (_input.LA(i) == JSParser.OPEN_PAREN) {
            int open = 1;
            while (open > 0) {
                int type = _input.LA(++i);
                if (type == Token.EOF) return false;
                if (type == JSParser.OPEN_PAREN) open++;
                if (type == JSParser.CLOSE_PAREN) open--;
            }
        }
        return _input.LA(i + 1) == JSParser.ARROW;
    }

    protected boolean braceAhead() {
        return _input.LA(1) == JSParser.OPEN_BRACE;
    }

    protected boolean parenAhead() {
        return _input.LA(1) == JSParser.OPEN_PAREN;
    }

    // super alone is an error, only super(...) super.x super[x]
    protected boolean superAccessAhead() {
        int next = _input.LA(1);
        return next == JSParser.OPEN_PAREN || next == JSParser.DOT || next == JSParser.OPEN_BRACKET;
    }

    protected void arrowBodyEnded() {
        arrowBodyEnd = _input.LT(-1).getTokenIndex();
    }

    // () => {} can't be called or indexed directly, so a "(" or "[" after it starts a new statement
    protected boolean afterArrowBody() {
        Token previous = _input.LT(-1);
        return previous != null && previous.getTokenIndex() == arrowBodyEnd;
    }

    @Override
    public void reset() {
        super.reset();
        arrowBodyEnd = -1;
    }
}
