package parser;

import org.antlr.v4.runtime.Token;

/** One error with its position. Columns start at 1, like in editors. */
record SourceError(int line, int column, String message) {

    static SourceError at(Token token, String message) {
        return new SourceError(token.getLine(), token.getCharPositionInLine() + 1, message);
    }

    @Override
    public String toString() {
        return "Error at " + line + ":" + column + " " + message;
    }
}
