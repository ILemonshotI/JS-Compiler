package parser;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;

import java.util.ArrayList;
import java.util.List;

/**
 * Syntax errors the grammar can't describe, like  5 = x  or a return outside a function.
 * JS calls them "early errors". Runs on the finished tree.
 */
class EarlyErrors extends JSParserBaseListener {

    private final List<SourceError> errors = new ArrayList<>();

    List<SourceError> errors() {
        return errors;
    }

    private void error(Token token, String message) {
        errors.add(SourceError.at(token, message));
    }


    // what can be on the left of "="

    @Override
    public void enterConditionalOrAssignment(JSParser.ConditionalOrAssignmentContext ctx) {
        if (ctx.assignmentOperator() == null) return;
        ParserRuleContext left = ctx.expression(0);
        boolean plainAssign = ctx.assignmentOperator().ASSIGN() != null;
        if (!isVariable(left) && !(plainAssign && isPattern(left))) {
            error(left.getStart(), "Invalid left-hand side in assignment");
        }
    }

    @Override
    public void enterPostfixExpression(JSParser.PostfixExpressionContext ctx) {
        if (!isVariable(ctx.expression())) error(ctx.getStart(), "Invalid left-hand side expression in postfix operation");
    }

    @Override
    public void enterPrefixExpression(JSParser.PrefixExpressionContext ctx) {
        if (!isVariable(ctx.expression())) error(ctx.getStart(), "Invalid left-hand side expression in prefix operation");
    }

    @Override
    public void enterForTarget(JSParser.ForTargetContext ctx) {
        if (ctx.expression() != null && !isVariable(ctx.expression()) && !isPattern(ctx.expression())) {
            error(ctx.getStart(), "Invalid left-hand side in for-loop");
        }
    }

    // x   a.b   a[i]   (x)
    private static boolean isVariable(ParseTree e) {
        if (e instanceof JSParser.MemberExpressionContext m) return m.OPTIONAL_CHAIN() == null;
        if (e instanceof JSParser.IndexExpressionContext i) return i.OPTIONAL_CHAIN() == null;
        if (!(e instanceof JSParser.PrimaryExpressionContext)) return false;

        JSParser.PrimaryContext primary = ((JSParser.PrimaryExpressionContext) e).primary();
        if (primary.identifier() != null) return true;
        return primary.expressionSequence() != null
            && primary.expressionSequence().expression().size() == 1
            && isVariable(primary.expressionSequence().expression(0));
    }

    // [a, b] = ...   ({ a, b: c } = ...)
    private static boolean isPattern(ParseTree e) {
        if (!(e instanceof JSParser.PrimaryExpressionContext)) return false;
        JSParser.PrimaryContext primary = ((JSParser.PrimaryExpressionContext) e).primary();

        if (primary.arrayLiteral() != null) {
            List<JSParser.ArrayElementContext> elements = primary.arrayLiteral().arrayElement();
            for (JSParser.ArrayElementContext element : elements) {
                boolean rest = element.ELLIPSIS() != null;
                // the rest must be the last thing before "]"
                if (rest && element.getStop().getTokenIndex() != lastInside(primary.arrayLiteral())) return false;
                if (!isPatternPart(element.expression(), !rest)) return false;
            }
            return true;
        }

        if (primary.objectLiteral() != null) {
            for (JSParser.PropertyContext p : primary.objectLiteral().property()) {
                if (p instanceof JSParser.MethodPropertyContext) return false;
                if (p instanceof JSParser.KeyValuePropertyContext kv && !isPatternPart(kv.expression(), true)) return false;
                if (p instanceof JSParser.SpreadPropertyContext s
                        && (!isVariable(s.expression()) || s.getStop().getTokenIndex() != lastInside(primary.objectLiteral()))) return false;
            }
            return true;
        }
        return false;
    }

    private static int lastInside(ParserRuleContext brackets) {
        ParseTree last = brackets.getChild(brackets.getChildCount() - 2);
        return last instanceof ParserRuleContext rule ? rule.getStop().getTokenIndex() : -1;
    }

    private static boolean isPatternPart(ParseTree e, boolean defaultAllowed) {
        if (defaultAllowed && e instanceof JSParser.ConditionalOrAssignmentContext a
                && a.assignmentOperator() != null && a.assignmentOperator().ASSIGN() != null) {
            e = a.expression(0);
        }
        return isVariable(e) || isPattern(e);
    }

    // ({ a = 1 }) alone is wrong, ({ a = 1 } = obj) is fine
    @Override
    public void enterDefaultValueProperty(JSParser.DefaultValuePropertyContext ctx) {
        ParseTree child = ctx;
        ParseTree parent = ctx.getParent();
        while (parent instanceof JSParser.PropertyContext || parent instanceof JSParser.ObjectLiteralContext
                || parent instanceof JSParser.ArrayElementContext || parent instanceof JSParser.ArrayLiteralContext
                || parent instanceof JSParser.PrimaryContext || parent instanceof JSParser.PrimaryExpressionContext
                || parent instanceof JSParser.ConditionalOrAssignmentContext) {
            if (parent instanceof JSParser.ConditionalOrAssignmentContext a) {
                if (a.assignmentOperator() != null && a.expression(0) == child) return;
                break;
            }
            child = parent;
            parent = parent.getParent();
        }
        if (parent instanceof JSParser.ForTargetContext) return;
        error(ctx.ASSIGN().getSymbol(), "Unexpected token '=', object literals use ':'");
    }


    // operators that can't be combined without parentheses

    @Override
    public void enterPowerExpression(JSParser.PowerExpressionContext ctx) {
        if (ctx.expression(0) instanceof JSParser.UnaryExpressionContext) {
            error(ctx.getStart(), "Unary operator before '**' needs parentheses, write (-a) ** b or -(a ** b)");
        }
    }

    @Override
    public void enterNullishExpression(JSParser.NullishExpressionContext ctx) {
        for (JSParser.ExpressionContext side : ctx.expression()) {
            if (side instanceof JSParser.OrExpressionContext || side instanceof JSParser.AndExpressionContext) {
                error(ctx.NULLISH().getSymbol(), "'??' can't be mixed with '||' or '&&' without parentheses");
            }
        }
    }

    @Override
    public void enterArrowFunction(JSParser.ArrowFunctionContext ctx) {
        if (isOperand(ctx)) error(ctx.ARROW().getSymbol(), "Arrow function needs parentheses here");
    }

    @Override
    public void enterYieldExpression(JSParser.YieldExpressionContext ctx) {
        if (isOperand(ctx)) error(ctx.getStart(), "'yield' needs parentheses here");

        ParserRuleContext function = enclosingFunction(ctx);
        if (function == null || function.getToken(JSParser.STAR, 0) == null) {
            error(ctx.getStart(), "'yield' is only allowed inside a generator function");
        }
    }

    // a + (x => x)  needs the parentheses,  a = x => x  and  a ? x => x : b  don't
    private static boolean isOperand(ParserRuleContext ctx) {
        ParserRuleContext parent = ctx.getParent();
        if (!(parent instanceof JSParser.ExpressionContext)) return false;
        if (parent instanceof JSParser.ArrowFunctionContext || parent instanceof JSParser.YieldExpressionContext) return false;
        return !(parent instanceof JSParser.ConditionalOrAssignmentContext) || parent.getChild(0) == ctx;
    }


    // statements and operators that only work in some places

    @Override
    public void enterVariableDeclarator(JSParser.VariableDeclaratorContext ctx) {
        if (ctx.ASSIGN() != null) return;
        boolean isConst = ctx.getParent().getToken(JSParser.CONST, 0) != null;
        if (isConst) error(ctx.getStart(), "Missing initializer in const declaration");
        else if (ctx.bindingTarget().identifier() == null) error(ctx.getStart(), "Missing initializer in destructuring declaration");
    }

    @Override
    public void enterReturnStatement(JSParser.ReturnStatementContext ctx) {
        if (enclosingFunction(ctx) == null) error(ctx.getStart(), "'return' outside of a function");
    }

    @Override
    public void enterUnaryExpression(JSParser.UnaryExpressionContext ctx) {
        if (ctx.AWAIT() != null) checkAwait(ctx);
    }

    @Override
    public void enterForOfStatement(JSParser.ForOfStatementContext ctx) {
        if (ctx.AWAIT() != null) checkAwait(ctx);
    }

    // outside of any function it's allowed, that's top level await in modules
    private void checkAwait(ParserRuleContext ctx) {
        ParserRuleContext function = enclosingFunction(ctx);
        if (function != null && function.getToken(JSParser.ASYNC, 0) == null) {
            error(ctx.getToken(JSParser.AWAIT, 0).getSymbol(), "'await' is only allowed inside an async function");
        }
    }

    @Override
    public void enterBreakStatement(JSParser.BreakStatementContext ctx) {
        checkJump(ctx, "break", ctx.identifier());
    }

    @Override
    public void enterContinueStatement(JSParser.ContinueStatementContext ctx) {
        checkJump(ctx, "continue", ctx.identifier());
    }

    private void checkJump(ParserRuleContext ctx, String word, JSParser.IdentifierContext label) {
        for (ParserRuleContext p = ctx.getParent(); p != null && !isFunction(p); p = p.getParent()) {
            if (label != null) {
                if (p instanceof JSParser.LabelledStatementContext l
                        && l.identifier().getText().equals(label.getText())) return;
            } else if (p instanceof JSParser.IterationStatementContext
                    || (p instanceof JSParser.SwitchStatementContext && word.equals("break"))) {
                return;
            }
        }
        if (label != null) error(label.getStart(), "Undefined label '" + label.getText() + "'");
        else error(ctx.getStart(), "'" + word + "' outside of a loop" + (word.equals("break") ? " or switch" : ""));
    }

    private static ParserRuleContext enclosingFunction(ParserRuleContext ctx) {
        ParserRuleContext p = ctx.getParent();
        while (p != null && !isFunction(p)) p = p.getParent();
        return p;
    }

    private static boolean isFunction(ParserRuleContext ctx) {
        return ctx instanceof JSParser.FunctionDeclarationContext
            || ctx instanceof JSParser.FunctionExpressionContext
            || ctx instanceof JSParser.ArrowFunctionContext
            || ctx instanceof JSParser.MethodDefinitionContext;
    }
}
