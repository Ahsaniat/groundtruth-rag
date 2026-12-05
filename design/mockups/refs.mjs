import { chromium } from "/home/ahsan/agency/harnesses/design/toolbox/node_modules/playwright/index.mjs";
import fs from "node:fs";

const targets = [
  ["01-arize-phoenix", "https://arize.com/docs/phoenix"],
  ["02-trulens", "https://www.trulens.org/"],
  ["03-langsmith", "https://www.langchain.com/langsmith"],
  ["04-braintrust", "https://www.braintrust.dev/"],
  ["05-elicit", "https://elicit.com/"],
  ["06-consensus", "https://consensus.app/"],
  ["07-scite", "https://scite.ai/"],
  ["08-stripe-press", "https://stripe.press/"],
  ["09-linear", "https://linear.app/"],
  ["10-honeycomb", "https://www.honeycomb.io/"],
  ["11-arena", "https://www.are.na/"],
  ["12-pentagram", "https://www.pentagram.com/"],
];

fs.mkdirSync("../research/refs", { recursive: true });
const browser = await chromium.launch({ executablePath: "/opt/google/chrome/chrome", headless: true });
for (const [name, url] of targets) {
  const page = await browser.newPage({ viewport: { width: 1200, height: 780 }, deviceScaleFactor: 1 });
  try {
    await page.goto(url, { waitUntil: "domcontentloaded", timeout: 25000 });
    await page.waitForTimeout(3500);
    await page.screenshot({ path: `../research/refs/${name}.jpg`, fullPage: false, type: "jpeg", quality: 78 });
    console.log(`ok ${name} ${await page.title()}`);
  } catch (e) {
    console.log(`fail ${name} ${String(e).slice(0, 120)}`);
  } finally {
    await page.close();
  }
}
await browser.close();
