import def, { a as b, c } from "./lib.js";
import * as all from "./all.js";
import "./side-effect.js";

export const version = 1;
export function hello() { }
export { b, c as default2 };
export * from "./other.js";
export default class { }
