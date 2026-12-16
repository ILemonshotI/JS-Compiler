// one line for each row of the precedence table, strongest first
a.b[0](1).c;
i++;
a && !b;
2 ** 3 ** 2;            // 2 ** (3 ** 2)
8 / 4 / 2;              // (8 / 4) / 2
10 - 4 - 3;             // (10 - 4) - 3
1 + 2 * 3;              // 1 + (2 * 3)
a < b == c > d;         // (a < b) == (c > d)
a && b && c;
a || b && c;            // a || (b && c)
a ? 1 : b ? 2 : 3;      // a ? 1 : (b ? 2 : 3)
a = b = 3;              // a = (b = 3)
