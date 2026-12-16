// normal, with default value and rest
function add(a, b = 1, ...rest) {
    return a + b;
}

// anonymous
const sub = function (a, b) { return a - b; };

// arrow
const square = x => x * x;
const makePoint = (x, y) => ({ x, y });
const log = (msg) => { console.log(msg); };

// higher order: takes a function, returns a function
const twice = fn => x => fn(fn(x));
[1, 2, 3].map(x => x * 2).filter(function (x) { return x > 2; }).reduce((a, b) => a + b, 0);

// IIFE
(function () { var hidden = 1; })();
(() => { })();

// async
async function load(url) {
    const res = await fetch(url);
    return await res.json();
}
const loadAll = async (urls) => { for await (const u of urls) await load(u); };
const later = async x => x;

// generator
function* counter() {
    let i = 0;
    while (true) yield i++;
}
function* both() { yield* counter(); yield; }

// methods
class Animal extends Base {
    #name = "cat";
    static count = 0;
    constructor(name) { super(name); this.#name = name; }
    get name() { return this.#name; }
    set name(value) { this.#name = value; }
    static create() { return new Animal("x").name; }
    async *walk() { yield 1; }
}
const obj = { run() { }, get size() { return 1; }, async stop() { } };
