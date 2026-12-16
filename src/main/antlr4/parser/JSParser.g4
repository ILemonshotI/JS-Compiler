parser grammar JSParser;

options {
    tokenVocab = JSLexer;
    superClass = JSParserBase;
}


program : sourceElement* EOF ;

// import / export are only allowed at the top level
sourceElement
    : importDeclaration
    | exportDeclaration
    | statementListItem
    ;

// declarations can't be the body of an if or a loop:  if (x) let y = 1;  is an error
statementListItem
    : declaration
    | statement
    ;

declaration
    : functionDeclaration
    | classDeclaration
    | lexicalDeclaration eos
    ;

statement
    : block
    | variableDeclaration eos
    | ifStatement
    | iterationStatement
    | switchStatement
    | tryStatement
    | returnStatement
    | breakStatement
    | continueStatement
    | throwStatement
    | withStatement
    | debuggerStatement
    | labelledStatement
    | emptyStatement
    | expressionStatement     // most general, so it's last
    ;

// end of statement: a real ";" or one that JS inserts by itself
eos
    : SEMICOLON
    | { canInsertSemicolon() }?
    ;


// simple statements

lexicalDeclaration  : ( LET | CONST ) variableDeclarator ( COMMA variableDeclarator )* ;
variableDeclaration : VAR variableDeclarator ( COMMA variableDeclarator )* ;
variableDeclarator  : bindingTarget ( ASSIGN expression )? ;

// "{", "function" and "class" at the start of a statement are never an expression
expressionStatement : { canStartExpressionStatement() }? expressionSequence eos ;

emptyStatement    : SEMICOLON ;
debuggerStatement : DEBUGGER eos ;

// the value / label must be on the same line
returnStatement   : RETURN ( { !newlineBefore() }? expressionSequence )? eos ;
breakStatement    : BREAK ( { !newlineBefore() }? identifier )? eos ;
continueStatement : CONTINUE ( { !newlineBefore() }? identifier )? eos ;
throwStatement    : THROW { !newlineBefore() }? expressionSequence eos ;


// compound statements

block : OPEN_BRACE statementListItem* CLOSE_BRACE ;

// an else belongs to the nearest if
ifStatement : IF OPEN_PAREN expressionSequence CLOSE_PAREN statement ( ELSE statement )? ;

iterationStatement
    : DO statement WHILE OPEN_PAREN expressionSequence CLOSE_PAREN SEMICOLON?                                # DoWhileStatement
    | WHILE OPEN_PAREN expressionSequence CLOSE_PAREN statement                                              # WhileStatement
    | FOR OPEN_PAREN forInit? SEMICOLON expressionSequence? SEMICOLON expressionSequence? CLOSE_PAREN statement # ForStatement
    | FOR OPEN_PAREN forTarget IN expressionSequence CLOSE_PAREN statement                                   # ForInStatement
    | FOR AWAIT? OPEN_PAREN forTarget { isWord("of") }? IDENTIFIER expression CLOSE_PAREN statement          # ForOfStatement
    ;

forInit   : variableDeclaration | lexicalDeclaration | expressionSequence ;
forTarget : ( VAR | LET | CONST ) bindingTarget | expression ;

// the grammar itself allows only one default
switchStatement
    : SWITCH OPEN_PAREN expressionSequence CLOSE_PAREN
      OPEN_BRACE caseClause* ( defaultClause caseClause* )? CLOSE_BRACE
    ;
caseClause    : CASE expressionSequence COLON statementListItem* ;
defaultClause : DEFAULT COLON statementListItem* ;

tryStatement  : TRY block ( catchClause finallyClause? | finallyClause ) ;
catchClause   : CATCH ( OPEN_PAREN bindingTarget CLOSE_PAREN )? block ;
finallyClause : FINALLY block ;

withStatement     : WITH OPEN_PAREN expressionSequence CLOSE_PAREN statement ;
labelledStatement : identifier COLON statement ;


// functions

functionDeclaration : ASYNC? FUNCTION STAR? identifier formalParameters functionBody ;
functionExpression  : ASYNC? FUNCTION STAR? identifier? formalParameters functionBody ;
functionBody        : OPEN_BRACE statementListItem* CLOSE_BRACE ;

formalParameters
    : OPEN_PAREN restElement CLOSE_PAREN
    | OPEN_PAREN bindingElement ( COMMA bindingElement )* ( COMMA restElement? )? CLOSE_PAREN
    | OPEN_PAREN CLOSE_PAREN
    ;

arrowParameters : identifier | formalParameters ;


// destructuring patterns:  let { a, b: [c, ...d] } = obj;

bindingTarget  : identifier | arrayPattern | objectPattern ;
bindingElement : bindingTarget ( ASSIGN expression )? ;
restElement    : ELLIPSIS bindingTarget ;

arrayPattern
    : OPEN_BRACKET restElement CLOSE_BRACKET
    | OPEN_BRACKET bindingElement? ( COMMA bindingElement? )* ( COMMA restElement )? CLOSE_BRACKET
    ;

objectPattern
    : OPEN_BRACE restElement CLOSE_BRACE
    | OPEN_BRACE bindingProperty ( COMMA bindingProperty )* ( COMMA restElement? )? CLOSE_BRACE
    | OPEN_BRACE CLOSE_BRACE
    ;

bindingProperty
    : propertyName COLON bindingElement
    | identifier ( ASSIGN expression )?
    ;


// classes

classDeclaration : CLASS identifier classTail ;
classExpression  : CLASS identifier? classTail ;
classTail        : ( EXTENDS expression )? OPEN_BRACE classElement* CLOSE_BRACE ;

classElement
    : STATIC? methodDefinition
    | STATIC block
    | STATIC? propertyName ( ASSIGN expression )? eos
    | SEMICOLON
    ;

methodDefinition
    : { isWord("get") }? IDENTIFIER propertyName OPEN_PAREN CLOSE_PAREN functionBody                 # Getter
    | { isWord("set") }? IDENTIFIER propertyName OPEN_PAREN bindingElement CLOSE_PAREN functionBody  # Setter
    | ASYNC? STAR? propertyName formalParameters functionBody                                        # Method
    ;


// modules

importDeclaration
    : IMPORT STRING eos
    | IMPORT importClause { isWord("from") }? IDENTIFIER STRING eos
    ;

importClause
    : identifier ( COMMA ( namespaceImport | moduleNames ) )?
    | namespaceImport
    | moduleNames
    ;

namespaceImport : STAR { isWord("as") }? IDENTIFIER identifier ;
moduleNames     : OPEN_BRACE ( moduleName ( COMMA moduleName )* COMMA? )? CLOSE_BRACE ;
moduleName      : identifierName ( { isWord("as") }? IDENTIFIER identifierName )? ;

exportDeclaration
    : EXPORT DEFAULT ( functionExpression | classExpression )
    | EXPORT DEFAULT { !functionOrClassAhead() }? expression eos
    | EXPORT STAR ( { isWord("as") }? IDENTIFIER identifierName )? { isWord("from") }? IDENTIFIER STRING eos
    | EXPORT moduleNames ( { isWord("from") }? IDENTIFIER STRING )? eos
    | EXPORT variableDeclaration eos
    | EXPORT declaration
    ;


// expressions
// one left recursive rule. ANTLR gives the alternative written first the highest
// precedence, so this list is the precedence table (strongest on top).
// everything is left associative unless it says <assoc=right>

expressionSequence : expression ( COMMA expression )* ;

expression
    // 1. values and access
    // () => { } is first because ANTLR ignores a predicate on the first alternative,
    // and primary needs its one:  async x => x  isn't the name "async" then  x => x
    : ASYNC? arrowParameters ARROW functionBody { arrowBodyEnded(); }                         # ArrowFunction
    | { !asyncArrowAhead() }? primary                                                         # PrimaryExpression
    | expression ( DOT | OPTIONAL_CHAIN ) ( identifierName | PRIVATE_IDENTIFIER )             # MemberExpression
    | expression { !afterArrowBody() }? OPTIONAL_CHAIN? OPEN_BRACKET expressionSequence CLOSE_BRACKET # IndexExpression
    | expression { !afterArrowBody() }? OPTIONAL_CHAIN? arguments                             # CallExpression
    | expression { !afterArrowBody() }? templateLiteral                                       # TaggedTemplateExpression

    // 2. postfix, must be on the same line as its operand
    | expression { !newlineBefore() }? ( PLUS_PLUS | MINUS_MINUS )                            # PostfixExpression

    // 3. prefix
    | ( PLUS_PLUS | MINUS_MINUS ) expression                                                  # PrefixExpression
    | ( NOT | BIT_NOT | PLUS | MINUS | TYPEOF | VOID | DELETE | AWAIT ) expression            # UnaryExpression

    // 4. power
    | <assoc=right> expression POWER expression                                               # PowerExpression

    // 5 - 6. arithmetic
    | expression ( STAR | SLASH | PERCENT ) expression                                        # MultiplicativeExpression
    | expression ( PLUS | MINUS ) expression                                                  # AdditiveExpression
    | expression ( LEFT_SHIFT | RIGHT_SHIFT | U_RIGHT_SHIFT ) expression                      # ShiftExpression

    // 7 - 8. comparison
    | expression ( LESS | GREATER | LESS_EQ | GREATER_EQ | INSTANCEOF | IN ) expression       # RelationalExpression
    | expression ( EQUALS | NOT_EQUALS | STRICT_EQ | STRICT_NOT_EQ ) expression               # EqualityExpression

    | expression BIT_AND expression                                                           # BitAndExpression
    | expression BIT_XOR expression                                                           # BitXorExpression
    | expression BIT_OR expression                                                            # BitOrExpression

    // 9 - 10. logical
    | expression AND expression                                                               # AndExpression
    | expression OR expression                                                                # OrExpression
    | expression NULLISH expression                                                           # NullishExpression

    // 11 - 12. condition and assignment. they share one level, like in the MDN table,
    // because  a ? b : c = d  means  a ? b : (c = d)
    | <assoc=right> expression ( QUESTION expression COLON | assignmentOperator ) expression  # ConditionalOrAssignment

    // arrow functions and yield take everything on their right
    | ASYNC? arrowParameters ARROW { !braceAhead() }? expression                              # ArrowFunction
    | { !newlineAfter() }? YIELD STAR? expression                                             # YieldExpression
    | YIELD                                                                                   # YieldExpression
    ;

assignmentOperator
    : ASSIGN | PLUS_ASSIGN | MINUS_ASSIGN | STAR_ASSIGN | SLASH_ASSIGN | PERCENT_ASSIGN | POWER_ASSIGN
    | LEFT_SHIFT_ASSIGN | RIGHT_SHIFT_ASSIGN | U_RIGHT_SHIFT_ASSIGN
    | BIT_AND_ASSIGN | BIT_OR_ASSIGN | BIT_XOR_ASSIGN
    | AND_ASSIGN | OR_ASSIGN | NULLISH_ASSIGN
    ;

arguments : OPEN_PAREN ( argument ( COMMA argument )* COMMA? )? CLOSE_PAREN ;
argument  : ELLIPSIS? expression ;

primary
    : functionExpression      // before identifier, "async" alone is also a name
    | identifier
    | literal
    | templateLiteral
    | THIS
    | SUPER { superAccessAhead() }?
    | OPEN_PAREN expressionSequence CLOSE_PAREN
    | arrayLiteral
    | objectLiteral
    | classExpression
    | newExpression
    | IMPORT DOT identifierName                       // import.meta
    | IMPORT OPEN_PAREN expression CLOSE_PAREN        // import("module")
    ;

newExpression
    : NEW DOT identifierName                          // new.target
    | NEW newTarget ( arguments | { !parenAhead() }? )
    ;

// what comes after "new". no calls here:  new a.b(c).d()  is  (new a.b(c)).d()
newTarget
    : primary
    | newTarget DOT ( identifierName | PRIVATE_IDENTIFIER )
    | newTarget OPEN_BRACKET expressionSequence CLOSE_BRACKET
    ;

literal
    : NULL_LITERAL | BOOLEAN | STRING | REGEX_LITERAL
    | numericLiteral
    ;

numericLiteral : INTEGER | FLOAT | HEX_NUMBER | OCTAL_NUMBER | BINARY_NUMBER | BIGINT ;

templateLiteral
    : TEMPLATE_START
      ( TEMPLATE_STRING | TEMPLATE_EXPR_START expressionSequence TEMPLATE_EXPR_END )*
      TEMPLATE_END
    ;

// elements are optional because of holes:  [1, , 3]
arrayLiteral : OPEN_BRACKET arrayElement? ( COMMA arrayElement? )* CLOSE_BRACKET ;
arrayElement : ELLIPSIS? expression ;

objectLiteral : OPEN_BRACE ( property ( COMMA property )* COMMA? )? CLOSE_BRACE ;

property
    : propertyName COLON expression                   # KeyValueProperty
    | methodDefinition                                # MethodProperty
    | ELLIPSIS expression                             # SpreadProperty
    | identifier ASSIGN expression                    # DefaultValueProperty   // only in ({ a = 1 } = obj)
    | identifier                                      # ShorthandProperty
    ;


// names

propertyName
    : identifierName
    | PRIVATE_IDENTIFIER
    | STRING
    | numericLiteral
    | OPEN_BRACKET expression CLOSE_BRACKET
    ;

// words that are only reserved in strict mode are still fine as names
identifier
    : IDENTIFIER | ASYNC | STATIC
    | IMPLEMENTS | INTERFACE | PACKAGE | PRIVATE | PROTECTED | PUBLIC
    ;

// after a dot or as a key, keywords are normal names:  obj.delete   { default: 1 }
identifierName
    : identifier
    | NULL_LITERAL | BOOLEAN
    | VAR | LET | CONST | BREAK | CASE | CATCH | CLASS | CONTINUE | DEBUGGER | DEFAULT | DELETE
    | DO | ELSE | ENUM | EXPORT | EXTENDS | FINALLY | FOR | FUNCTION | IF | IMPORT | IN | INSTANCEOF
    | NEW | RETURN | SUPER | SWITCH | THIS | THROW | TRY | TYPEOF | VOID | WHILE | WITH | YIELD | AWAIT
    ;
