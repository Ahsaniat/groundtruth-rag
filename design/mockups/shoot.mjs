import { chromium } from "/home/ahsan/agency/harnesses/design/toolbox/node_modules/playwright/index.mjs";

const [url, out, width = "1440", height = "1000"] = process.argv.slice(2);
if (!url || !out) {
  console.error("usage: shoot <url> <out.png> [width] [height]");
  process.exit(2);
}
const browser = await chromium.launch({ executablePath: "/opt/google/chrome/chrome", headless: true });
try {
  const page = await browser.newPage({ viewport: { width: Number(width), height: Number(height) } });
  await page.goto(url, { waitUntil: "networkidle" });
  await page.waitForTimeout(1000);
  await page.screenshot({ path: out, fullPage: true });
  console.log(JSON.stringify({ output: out, title: await page.title(), height: await page.evaluate(() => document.documentElement.scrollHeight) }));
} finally {
  await browser.close();
}
