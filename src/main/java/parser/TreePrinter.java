package parser;

import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

/**
 * Prints the parse tree, children are indented under their parent.
 * A node with a single child stays on the same line:  PrimaryExpression > Identifier > 'x'
 */
class TreePrinter {

    static String print(ParseTree tree) {
        StringBuilder out = new StringBuilder();
        print(tree, 0, out);
        return out.toString();
    }

    private static void print(ParseTree node, int depth, StringBuilder out) {
        out.append("  ".repeat(depth)).append(name(node));
        while (node.getChildCount() == 1) {
            node = node.getChild(0);
            out.append(" > ").append(name(node));
        }
        out.append("\n");

        for (int i = 0; i < node.getChildCount(); i++) {
            print(node.getChild(i), depth + 1, out);
        }
    }

    private static String name(ParseTree node) {
        if (node instanceof TerminalNode leaf) {
            if (leaf.getSymbol().getType() == Token.EOF) return "EOF";
            return "'" + leaf.getText().replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t") + "'";
        }
        if (node instanceof JSParser.ConditionalOrAssignmentContext e) {
            return e.QUESTION() != null ? "ConditionalExpression" : "AssignmentExpression";
        }
        // eos with no ";" in the source
        if (node instanceof JSParser.EosContext && node.getChildCount() == 0) return "Eos (inserted)";

        return node.getClass().getSimpleName().replace("Context", "");
    }
}
