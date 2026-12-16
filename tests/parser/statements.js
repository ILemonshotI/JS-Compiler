// simple statements
var a = 1, b;
let x = 5;
const PI = 3.14;
x += a * 2;
let [first, , third = 3, ...others] = [1, 2];
let { name, age: years = 18 } = { name: "Ali" };
[a, b] = [b, a];
;

// conditions
if (x > 5) {
    x--;
} else if (x === 5) x = 0;
else {
    x++;
}

switch (x) {
    case 1:
    case 2:
        a = "small";
        break;
    default:
        a = `x is ${x + 1}`;
}

// loops
for (let i = 0, n = 10; i < n; i++) {
    if (i % 2) continue;
    if (i > 8) break;
}
for (const key in { p: 1, "q": 2, [a]: 3 }) console.log(key);
for (const value of [1, 2, 3]) { }
while (x > 0) x--;
do {
    x++;
} while (x < 3);
outer: for (;;) {
    for (;;) break outer;
}

// errors
try {
    throw new Error("bad");
} catch (e) {
    console.log(e.message);
} finally {
    x = null;
}

// no semicolons, the parser adds them at the line breaks
let p = 1
let q = p
++q
const f = () => { }
[1, 2].map(f)
