import { chromium } from "/home/ahsan/agency/harnesses/design/toolbox/node_modules/playwright/index.mjs";

const browser = await chromium.launch({ executablePath: "/opt/google/chrome/chrome", headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 1200 }, deviceScaleFactor: 1 });
await page.goto("file:///home/ahsan/artemis/projects/groundtruth/design/review.html", { waitUntil: "networkidle" });
await page.waitForTimeout(900);
for (const id of ["board-a", "board-b", "board-c"]) {
  const el = page.locator("#" + id);
  const out = "/home/ahsan/artemis/projects/groundtruth/design/" + id + ".png";
  await el.screenshot({ path: out });
  console.log(out, JSON.stringify(await el.boundingBox()));
}
await browser.close();
