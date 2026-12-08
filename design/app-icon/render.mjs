// Renders every icon variant to PNG for quick review.
// Usage: npm install && npm run render
import { readFileSync, writeFileSync, mkdirSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { Resvg } from "@resvg/resvg-js";

const here = dirname(fileURLToPath(import.meta.url));
const variantsDir = join(here, "variants");
const outDir = join(here, "preview");
mkdirSync(outDir, { recursive: true });

const sizes = [512, 192, 48];
const files = readdirSync(variantsDir).filter((f) => f.endsWith(".svg") && !f.includes("-foreground") && !f.includes("-monochrome"));

for (const file of files) {
  const svg = readFileSync(join(variantsDir, file), "utf8");
  for (const size of sizes) {
    const png = new Resvg(svg, {
      fitTo: { mode: "width", value: size },
      background: "rgba(0,0,0,0)",
    }).render().asPng();
    const name = file.replace(/\.svg$/, `-${size}.png`);
    writeFileSync(join(outDir, name), png);
    console.log(`rendered ${name}`);
  }
}
