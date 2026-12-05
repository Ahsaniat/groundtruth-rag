import { test, expect } from "@playwright/test";
import { appendFileSync, mkdirSync } from "node:fs";

const WIDTHS: Record<string, number> = {
  "mobile-360": 360,
  "tablet-768": 768,
  "desktop-1440": 1440
};

async function settle(page: import("@playwright/test").Page): Promise<void> {
  await page.waitForTimeout(1200);
}

async function recordOverflow(
  page: import("@playwright/test").Page,
  width: number,
  screen: string
): Promise<void> {
  const numbers = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    innerWidth: window.innerWidth
  }));
  const line = `${width} ${screen} scrollWidth=${numbers.scrollWidth} innerWidth=${numbers.innerWidth}`;
  appendFileSync("../reports/wp2b-overflow.txt", `${line}\n`);
  console.log(`OVERFLOW ${line}`);
  if (width === 360) {
    expect(numbers.scrollWidth, `${screen} horizontal overflow at 360`).toBeLessThanOrEqual(
      numbers.innerWidth + 1
    );
  }
}

async function recordEvalScroll(
  page: import("@playwright/test").Page,
  width: number
): Promise<void> {
  if (width !== 360) return;
  const numbers = await page.evaluate(() => {
    const wrapper = document.querySelector(".eval-table-wrap");
    return wrapper
      ? {
          tableScrollWidth: wrapper.scrollWidth,
          tableClientWidth: wrapper.clientWidth,
          pageScrollWidth: document.documentElement.scrollWidth,
          innerWidth: window.innerWidth
        }
      : null;
  });
  if (!numbers) throw new Error("Evaluation table wrapper not found");
  const line =
    `360 eval table scrollWidth=${numbers.tableScrollWidth} ` +
    `clientWidth=${numbers.tableClientWidth} ` +
    `pageScrollWidth=${numbers.pageScrollWidth} innerWidth=${numbers.innerWidth}`;
  appendFileSync("../reports/wp2c-eval-fix.log", `${line}\n`);
  console.log(`EVAL-SCROLL ${line}`);
  expect(numbers.tableScrollWidth, "eval table should scroll inside its box").toBeGreaterThan(
    numbers.tableClientWidth
  );
  expect(numbers.pageScrollWidth, "the page should not scroll").toBeLessThanOrEqual(
    numbers.innerWidth + 1
  );
}

test("Field Notes live data on all three screens", async ({ page }, testInfo) => {
  const width = WIDTHS[testInfo.project.name];
  if (!width) throw new Error(`Unknown project ${testInfo.project.name}`);

  mkdirSync("../reports/shots", { recursive: true });

  const pageErrors: string[] = [];
  const consoleErrors: string[] = [];
  page.on("pageerror", (error) => pageErrors.push(error.message));
  page.on("console", (message) => {
    if (message.type() === "error") consoleErrors.push(message.text());
  });

  await page.goto("/");
  await expect(page.getByTestId("question")).toHaveValue(/pgvector/);
  await expect(page.locator("footer.colophon")).toHaveCount(1);
  await expect(page.locator(".site-footer")).toHaveCount(0);
  await expect(page.locator(".issue")).toContainText("Spring Boot 4.2 / Java 21");

  await settle(page);
  await page.getByTestId("ask-button").click();
  await expect(page.getByTestId("answer")).toBeVisible();
  await expect(page.getByTestId("verdict")).toContainText("supported");
  await expect(page.locator('[data-testid="evidence"] .ev').first()).toBeVisible();
  await expect(page.locator("[data-testid=trace-table] tbody tr")).toHaveCount(6);
  await settle(page);
  await recordOverflow(page, width, "ask");
  await page.screenshot({
    path: `../reports/shots/fieldnotes-ask-${width}.png`,
    fullPage: true
  });

  await settle(page);
  await page.getByTestId("nav-corpus").click();
  await expect(page.getByTestId("doc-count")).toHaveText("10");
  await expect(page.locator(".doc")).toHaveCount(10);
  await expect(page.locator("#corpus-title")).toContainText("24 chunks");
  await settle(page);
  await recordOverflow(page, width, "corpus");
  await page.screenshot({
    path: `../reports/shots/fieldnotes-corpus-${width}.png`,
    fullPage: true
  });

  await settle(page);
  await page.getByTestId("nav-eval").click();
  await expect(page.getByTestId("eval-button")).toBeVisible();
  await page.getByTestId("eval-button").click();
  await expect(page.getByTestId("metrics")).toBeVisible({ timeout: 60_000 });
  await expect(page.locator(".eval-table tbody tr")).toHaveCount(20);
  await expect(page.getByTestId("report-link")).toHaveAttribute(
    "href",
    /^\/api\/eval\/runs\/[0-9a-f-]+\/report$/
  );
  await expect(page.locator(".mk.pass").first()).toContainText("hit");
  await expect(page.locator(".mk.fail").first()).toContainText("miss");
  await settle(page);
  await recordOverflow(page, width, "eval");
  await recordEvalScroll(page, width);
  await page.screenshot({
    path: `../reports/shots/fieldnotes-eval-${width}.png`,
    fullPage: true
  });

  await settle(page);
  await page.getByTestId("nav-corpus").click();
  await settle(page);
  await page.getByTestId("nav-eval").click();
  await expect(page.getByTestId("metrics")).toBeVisible({ timeout: 20_000 });
  await expect(page.locator(".eval-table tbody tr")).toHaveCount(20);
  await expect(page.getByTestId("report-link")).toBeVisible();

  const consoleSummary = consoleErrors.length > 0 ? consoleErrors.join(" | ") : "none";
  console.log(
    `BROWSER ${testInfo.project.name} consoleErrors=${consoleSummary} pageErrors=${
      pageErrors.length > 0 ? pageErrors.join(" | ") : "none"
    }`
  );
  testInfo.annotations.push({ type: "console-errors", description: consoleSummary });
  expect(pageErrors, `Uncaught page errors: ${pageErrors.join("; ")}`).toEqual([]);
});
