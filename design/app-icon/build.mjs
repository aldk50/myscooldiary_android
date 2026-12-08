// Builds Android adaptive layers and PNG previews from the source SVGs.
// Usage: npm install && node build.mjs
import { readFileSync, writeFileSync, mkdirSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { Resvg } from "@resvg/resvg-js";

const here = dirname(fileURLToPath(import.meta.url));
const variantsDir = join(here, "variants");
const adaptiveDir = join(variantsDir, "adaptive");
const outDir = join(here, "preview");
mkdirSync(adaptiveDir, { recursive: true });
mkdirSync(outDir, { recursive: true });

const sources = readdirSync(variantsDir).filter(
  (f) => f.endsWith(".svg") && !f.includes("-foreground") && !f.includes("-monochrome"),
);

function split(svg) {
  const defs = svg.match(/<defs>[\s\S]*?<\/defs>/)?.[0] ?? "";
  const backgrounds = [...svg.matchAll(/<rect\b[^>]*data-layer="background"[^>]*\/>/g)].map((m) => m[0]);
  const body = svg
    .replace(/<defs>[\s\S]*?<\/defs>/, "")
    .replace(/<rect\b[^>]*data-layer="background"[^>]*\/>/g, "")
    .replace(/^[\s\S]*?<svg[^>]*>/, "")
    .replace(/<\/svg>\s*$/, "")
    .trim();
  return { defs, backgrounds, body };
}

const THEME_FONT = "Segoe UI, Arial, sans-serif";

// Scale that keeps each artwork inside the adaptive-icon circle safe area.
const SAFE_SCALE = {
  "01-open-diary": 0.78,
  "01a-open-diary-large": 0.79,
  "01b-open-diary-xlarge": 0.77,
  "01c-open-diary-clean": 0.78,
  "02-closed-diary": 0.68,
  "03-schedule-check": 0.71,
  "04-letter-d": 0.78,
  "05-planner-tabs": 0.70,
  "06-diary-pencil": 0.72,
  "07-diary-page": 0.74,
  "08-open-book-check": 0.80,
  "09-backpack": 0.78,
  "10-timetable": 0.75,
  "11-grade-medal": 0.78,
};

const TITLES = {
  "01-open-diary": "Открытый дневник",
  "01a-open-diary-large": "Крупнее (+8%)",
  "01b-open-diary-xlarge": "Максимум (+15%)",
  "01c-open-diary-clean": "Крупнее и чище",
  "02-closed-diary": "Дневник с закладкой",
  "03-schedule-check": "Расписание и оценки",
  "04-letter-d": "Монограмма «Д»",
  "05-planner-tabs": "Планер с закладками",
  "06-diary-pencil": "Дневник с карандашом",
  "07-diary-page": "Страница дневника",
  "08-open-book-check": "Дневник с галочкой",
  "09-backpack": "Ранец",
  "10-timetable": "Расписание",
  "11-grade-medal": "Оценки и медаль",
};

for (const file of sources) {
  const id = file.replace(/\.svg$/, "");
  const svg = readFileSync(join(variantsDir, file), "utf8");
  const { defs, backgrounds, body } = split(svg);

  // Adaptive foreground: keep the artwork inside the 66dp safe circle.
  const scale = SAFE_SCALE[id] ?? 0.72;
  const foreground = `<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 108 108">\n${defs}\n<g transform="translate(54 54) scale(${scale}) translate(-54 -54)">\n${body}\n</g>\n</svg>\n`;
  writeFileSync(join(adaptiveDir, `${id}-foreground.svg`), foreground);

  // Adaptive background: full-bleed layer only.
  const background = `<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 108 108">\n${defs}\n${backgrounds.join("\n")}\n</svg>\n`;
  writeFileSync(join(adaptiveDir, `${id}-background.svg`), background);

  // PNGs for review.
  for (const size of [512, 192, 96, 48]) {
    const png = new Resvg(svg, { fitTo: { mode: "width", value: size } }).render().asPng();
    writeFileSync(join(outDir, `${id}-${size}.png`), png);
  }
}

// Contact sheets.
const cardW = 400;
const sheetH = 780;

function makeSheet(ids, { file, eyebrow, title, labels = {} }) {
  const sheetW = cardW * ids.length;
  const cards = ids.map((id, i) => {
    const svg = readFileSync(join(variantsDir, `${id}.svg`), "utf8");
    const png = new Resvg(svg, { fitTo: { mode: "width", value: 300 } }).render().asPng().toString("base64");
    const small = new Resvg(svg, { fitTo: { mode: "width", value: 48 } }).render().asPng().toString("base64");
    const x = i * cardW;
    return `
      <g>
        <rect x="${x + 24}" y="130" width="352" height="470" rx="26" fill="#FFFFFF"/>
        <image x="${x + 50}" y="156" width="300" height="300" href="data:image/png;base64,${png}"/>
        <text x="${x + 50}" y="492" font-family="${THEME_FONT}" font-size="26" font-weight="600" fill="#0B2B1D">${id.split("-")[0]}</text>
        <text x="${x + 50}" y="530" font-family="${THEME_FONT}" font-size="21" fill="#3E5146">${labels[id] ?? TITLES[id] ?? id}</text>
        <image x="${x + 50}" y="556" width="48" height="48" href="data:image/png;base64,${small}"/>
        <text x="${x + 110}" y="589" font-family="${THEME_FONT}" font-size="16" fill="#7A8A7F">48 × 48 px</text>
      </g>`;
  }).join("");

  const sheet = `<svg xmlns="http://www.w3.org/2000/svg" width="${sheetW}" height="${sheetH}" viewBox="0 0 ${sheetW} ${sheetH}">
    <rect width="${sheetW}" height="${sheetH}" fill="#F4F7EC"/>
    <text x="48" y="62" font-family="${THEME_FONT}" font-size="20" font-weight="600" fill="#6A7A6F" letter-spacing="3">${eyebrow}</text>
    <text x="48" y="108" font-family="Georgia, serif" font-size="40" fill="#0B2B1D">${title}</text>
    ${cards}
  </svg>`;

  writeFileSync(
    join(outDir, file),
    new Resvg(sheet, { font: { loadSystemFonts: true, defaultFontFamily: "Segoe UI" } }).render().asPng(),
  );
}

makeSheet(["01-open-diary", "02-closed-diary", "03-schedule-check", "04-letter-d"], {
  file: "sheet.png",
  eyebrow: "MYSCoOLDIARY · ICON OPTIONS",
  title: "Четыре варианта иконки",
});

makeSheet(["01-open-diary", "01a-open-diary-large", "01b-open-diary-xlarge", "01c-open-diary-clean"], {
  file: "sheet-open-diary.png",
  eyebrow: "MYSCoOLDIARY · VARIANT 01",
  title: "Открытый дневник — крупнее",
  labels: { "01-open-diary": "Оригинал" },
});

makeSheet(["05-planner-tabs", "06-diary-pencil", "07-diary-page"], {
  file: "sheet-new.png",
  eyebrow: "MYSCoOLDIARY · NEW DIRECTIONS",
  title: "Новые направления",
});

makeSheet(["08-open-book-check", "09-backpack", "10-timetable", "11-grade-medal"], {
  file: "sheet-new2.png",
  eyebrow: "MYSCoOLDIARY · DIRECTIONS II",
  title: "Ещё варианты",
});

// Circle-masked adaptive previews (what a round launcher mask shows).
for (const file of sources) {
  const id = file.replace(/\.svg$/, "");
  const bg = readFileSync(join(adaptiveDir, `${id}-background.svg`), "utf8");
  const fg = readFileSync(join(adaptiveDir, `${id}-foreground.svg`), "utf8");
  const px = 432;
  const bg64 = new Resvg(bg, { fitTo: { mode: "width", value: px } }).render().asPng().toString("base64");
  const fg64 = new Resvg(fg, { fitTo: { mode: "width", value: px } }).render().asPng().toString("base64");
  const r = (px * 72) / 108 / 2;
  const composite = `<svg xmlns="http://www.w3.org/2000/svg" width="${px}" height="${px}" viewBox="0 0 ${px} ${px}">
    <defs><clipPath id="m"><circle cx="${px / 2}" cy="${px / 2}" r="${r}"/></clipPath></defs>
    <g clip-path="url(#m)">
      <image width="${px}" height="${px}" href="data:image/png;base64,${bg64}"/>
      <image width="${px}" height="${px}" href="data:image/png;base64,${fg64}"/>
    </g>
  </svg>`;
  writeFileSync(join(outDir, `${id}-adaptive-round.png`), new Resvg(composite).render().asPng());
}

console.log(`built ${sources.length} variants → ${outDir}`);
