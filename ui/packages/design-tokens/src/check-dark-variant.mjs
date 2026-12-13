import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { compile } from "tailwindcss";

const packageRoot = fileURLToPath(new URL("..", import.meta.url));
const tailwindEntry = fileURLToPath(
  new URL("../../../node_modules/tailwindcss/index.css", import.meta.url)
);

const compiler = await compile(
  '@import "tailwindcss";\n@import "./src/tailwind.css";',
  {
    base: packageRoot,
    loadStylesheet(id, base) {
      const path = id === "tailwindcss" ? tailwindEntry : resolve(base, id);
      return { content: readFileSync(path, "utf8"), base: dirname(path) };
    },
    loadModule() {
      throw new Error("Tailwind plugins are not supported in this check");
    },
  }
);

const output = compiler.build(["dark:flex"]);
const selector = output
  .split("\n")
  .find((line) => line.includes(".dark\\:flex"));

if (!selector) {
  console.error("The dark variant did not generate a selector.");
  process.exit(1);
}

const expected = ':not(:is([data-theme="light"], [data-theme="light"] *))';

if (!selector.includes(expected)) {
  console.error(
    "The dark variant is not scoped to the nearest appearance. " +
      `Expected ${expected} in:\n${selector.trim()}`
  );
  process.exit(1);
}

console.log("Dark variant scopes nested light containers correctly.");
