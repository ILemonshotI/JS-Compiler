/*
 * JavaScript (ES2025) lexer - compilers project, part 1
 * Damascus University, Faculty of Information Engineering, 4th year AI.
 *
 * ANTLR takes the longest match, and on a tie the rule written first wins.
 * That's why keywords come before IDENTIFIER and error rules come last.
 */
lexer grammar JSLexer;

options {
    superClass = JSLexerBase;
}

// bad tokens go here, JSLexerBase reports them as errors
channels { ERRORS }

// only set from code (onCloseBrace)
tokens { TEMPLATE_EXPR_END }


// ---------- comments ----------
// HIDDEN instead of skip so we can still print them

MULTI_LINE_COMMENT  : '/*' .*? '*/'                -> channel(HIDDEN) ;
SINGLE_LINE_COMMENT : '//' ~[\r\n\u2028\u2029]*    -> channel(HIDDEN) ;

// "/*" never closed. can't contain "*/" or it would eat the rest of the file
UNTERMINATED_COMMENT : '/*' ( ~'*' | '*'+ ~[*/] )* '*'* EOF -> channel(ERRORS) ;


// ---------- regex  /ab+c/gi ----------
// regexAllowed() checks the previous token to tell regex from divide.
// above the operators so "/=abc/" is still a regex

REGEX_LITERAL
    : '/' RegexFirstChar RegexChar* { regexAllowed() }? '/' IdPart*
    ;

fragment RegexFirstChar : ~[*/\\[\r\n\u2028\u2029] | RegexBackslash | RegexClass ;
fragment RegexChar      : ~[/\\[\r\n\u2028\u2029]  | RegexBackslash | RegexClass ;
fragment RegexBackslash : '\\' ~[\r\n\u2028\u2029] ;
// "/" inside [...] doesn't end the regex:  /[/]/
fragment RegexClass     : '[' ( ~[\]\\\r\n\u2028\u2029] | RegexBackslash )* ']' ;


// ---------- operators ----------

OPEN_BRACE    : '{' { onOpenBrace(); } ;
CLOSE_BRACE   : '}' { onCloseBrace(); } ;   // can become TEMPLATE_EXPR_END
OPEN_PAREN    : '(' ;
CLOSE_PAREN   : ')' ;
OPEN_BRACKET  : '[' ;
CLOSE_BRACKET : ']' ;
SEMICOLON     : ';' ;
COMMA         : ',' ;
ELLIPSIS      : '...' ;
DOT           : '.' ;
COLON         : ':' ;
// a?.5:1 is "?" then ".5", not "?."
OPTIONAL_CHAIN : '?.' { !Character.isDigit(_input.LA(1)) }? ;
QUESTION       : '?' ;
ARROW          : '=>' ;

// arithmetic
PLUS        : '+' ;
MINUS       : '-' ;
STAR        : '*' ;
SLASH       : '/' ;
PERCENT     : '%' ;
POWER       : '**' ;
PLUS_PLUS   : '++' ;
MINUS_MINUS : '--' ;

// comparison
LESS          : '<' ;
GREATER       : '>' ;
LESS_EQ       : '<=' ;
GREATER_EQ    : '>=' ;
EQUALS        : '==' ;
NOT_EQUALS    : '!=' ;
STRICT_EQ     : '===' ;
STRICT_NOT_EQ : '!==' ;

// bitwise
LEFT_SHIFT     : '<<' ;
RIGHT_SHIFT    : '>>' ;
U_RIGHT_SHIFT  : '>>>' ;
BIT_AND        : '&' ;
BIT_OR         : '|' ;
BIT_XOR        : '^' ;
BIT_NOT        : '~' ;

// logical
NOT      : '!' ;
AND      : '&&' ;
OR       : '||' ;
NULLISH  : '??' ;

// assignment
ASSIGN               : '=' ;
PLUS_ASSIGN          : '+=' ;
MINUS_ASSIGN         : '-=' ;
STAR_ASSIGN          : '*=' ;
SLASH_ASSIGN         : '/=' ;
PERCENT_ASSIGN       : '%=' ;
POWER_ASSIGN         : '**=' ;
LEFT_SHIFT_ASSIGN    : '<<=' ;
RIGHT_SHIFT_ASSIGN   : '>>=' ;
U_RIGHT_SHIFT_ASSIGN : '>>>=' ;
BIT_AND_ASSIGN       : '&=' ;
BIT_OR_ASSIGN        : '|=' ;
BIT_XOR_ASSIGN       : '^=' ;
AND_ASSIGN           : '&&=' ;
OR_ASSIGN            : '||=' ;
NULLISH_ASSIGN       : '??=' ;


// ---------- null / boolean ----------

NULL_LITERAL : 'null' ;
BOOLEAN      : 'true' | 'false' ;


// ---------- keywords ----------
// must stay above IDENTIFIER. of/get/set/from/as are left out on purpose,
// they're only keywords in some places so the parser handles them

// variable declarations
VAR   : 'var' ;
LET   : 'let' ;
CONST : 'const' ;

BREAK      : 'break' ;
CASE       : 'case' ;
CATCH      : 'catch' ;
CLASS      : 'class' ;
CONTINUE   : 'continue' ;
DEBUGGER   : 'debugger' ;
DEFAULT    : 'default' ;
DELETE     : 'delete' ;
DO         : 'do' ;
ELSE       : 'else' ;
ENUM       : 'enum' ;
EXPORT     : 'export' ;
EXTENDS    : 'extends' ;
FINALLY    : 'finally' ;
FOR        : 'for' ;
FUNCTION   : 'function' ;
IF         : 'if' ;
IMPORT     : 'import' ;
IN         : 'in' ;
INSTANCEOF : 'instanceof' ;
NEW        : 'new' ;
RETURN     : 'return' ;
SUPER      : 'super' ;
SWITCH     : 'switch' ;
THIS       : 'this' ;
THROW      : 'throw' ;
TRY        : 'try' ;
TYPEOF     : 'typeof' ;
VOID       : 'void' ;
WHILE      : 'while' ;
WITH       : 'with' ;
YIELD      : 'yield' ;
ASYNC      : 'async' ;
AWAIT      : 'await' ;
STATIC     : 'static' ;

// reserved in strict mode
IMPLEMENTS : 'implements' ;
INTERFACE  : 'interface' ;
PACKAGE    : 'package' ;
PRIVATE    : 'private' ;
PROTECTED  : 'protected' ;
PUBLIC     : 'public' ;


// ---------- numbers ----------
// "_" only between digits: 1_000 ok, 1__0 / _1 / 1_ not
// BIGINT first so 123n isn't read as 123 then n

BIGINT
    : ( DecimalInt | '0' [xX] HexDigits | '0' [oO] OctalDigits | '0' [bB] BinaryDigits ) 'n'
    ;

HEX_NUMBER    : '0' [xX] HexDigits ;
// 017 is old style octal (= 15)
OCTAL_NUMBER  : '0' [oO] OctalDigits | '0' [0-7]+ ;
BINARY_NUMBER : '0' [bB] BinaryDigits ;

FLOAT
    : DecimalInt '.' Digits? Exponent?    // 3.14   5.   1.e3
    | '.' Digits Exponent?                // .5
    | DecimalInt Exponent                 // 1e3
    ;

// 08 and 09 still count as decimal
INTEGER : DecimalInt | '0' [0-9]* [89] [0-9]* ;

// bad numbers like 1__0, 0x, 0b102, 3abc, 1e+
// only wins when it's longer than a valid number
INVALID_NUMBER
    : ( [0-9] | '.' [0-9] ) [0-9a-zA-Z_$]* ( '.' [0-9a-zA-Z_$]* )?   -> channel(ERRORS)
    ;

fragment DecimalInt   : '0' | [1-9] ( '_'? [0-9] )* ;
fragment Digits       : [0-9] ( '_'? [0-9] )* ;
fragment Exponent     : [eE] [+-]? Digits ;
fragment HexDigits    : HexDigit ( '_'? HexDigit )* ;
fragment OctalDigits  : [0-7] ( '_'? [0-7] )* ;
fragment BinaryDigits : [01] ( '_'? [01] )* ;
fragment HexDigit     : [0-9a-fA-F] ;


// ---------- strings ----------
// no raw newlines inside, but backslash + newline continues the string

STRING
    : '"'  DoubleStringChar* '"'
    | '\'' SingleStringChar* '\''
    ;

fragment DoubleStringChar : ~["\\\r\n] | EscapeSequence ;
fragment SingleStringChar : ~['\\\r\n] | EscapeSequence ;

fragment EscapeSequence
    : '\\' ( '\r\n'                          // line continuation (CRLF)
           | 'x' HexDigit HexDigit           // \x41
           | 'u' HexDigit HexDigit HexDigit HexDigit   // 4 hex digits
           | 'u{' HexDigit+ '}'              // \u{1F600}
           | ~[xu]                           // \n \t \' etc, and \ + newline
           )
    ;

// closed string with a bad escape like "\x4G". STRING wins if it's valid
INVALID_ESCAPE_STRING
    : ( '"'  ( ~["\\\r\n] | '\\' ( '\r\n' | . ) )* '"'
      | '\'' ( ~['\\\r\n] | '\\' ( '\r\n' | . ) )* '\''
      ) -> channel(ERRORS)
    ;

// no closing quote before end of line:  var s = "abc
UNTERMINATED_STRING
    : ( '"'  ( ~["\\\r\n] | '\\' ( '\r\n' | . ) )*
      | '\'' ( ~['\\\r\n] | '\\' ( '\r\n' | . ) )*
      ) -> channel(ERRORS)
    ;


// ---------- templates  `...${expr}...` ----------
// "`" pushes TEMPLATE mode, "${" pushes normal mode back, and the matching
// "}" pops it (onCloseBrace). modes are a stack so nesting just works

TEMPLATE_START : '`' { onTemplateStart(); } -> pushMode(TEMPLATE) ;


// ---------- identifiers ----------
// unicode letters, $ and _.  #name is a private class field

IDENTIFIER         : IdStart IdPart* ;
PRIVATE_IDENTIFIER : '#' IdStart IdPart* ;

fragment IdStart       : [\p{ID_Start}$_] | UnicodeEscape ;
fragment IdPart        : [\p{ID_Continue}$\u200C\u200D] | UnicodeEscape ;
fragment UnicodeEscape : '\\u' HexDigit HexDigit HexDigit HexDigit | '\\u{' HexDigit+ '}' ;


// ---------- whitespace ----------

WHITESPACE      : [\t\u000B\u000C\u0020\u00A0\uFEFF\p{Zs}]+ -> skip ;
LINE_TERMINATOR : [\r\n\u2028\u2029]+                       -> skip ;

// nothing else matched -> error (@, \ ...)
ERROR_CHAR : . -> channel(ERRORS) ;


mode TEMPLATE;

TEMPLATE_END        : '`'  { onTemplateEnd(); }        -> popMode ;
TEMPLATE_EXPR_START : '${' { onTemplateExprStart(); }  -> pushMode(DEFAULT_MODE) ;

// template text, anything except ` and ${ (a lone $ is fine)
TEMPLATE_STRING
    : ( ~[`\\$] | '\\' . | '$' { _input.LA(1) != '{' }? )+
    ;
