import { test, expect } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";
import { writeFileSync } from "node:fs";

test("axe critical and serious checks at 1440", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop-1440", "The accessibility pass runs at 1440.");

  const results: Record<string, unknown> = {};
  const blocking: Array<{ screen: string; id: string; impact: string | null; help: string }> = [];

  async function audit(screen: string) {
    const report = await new AxeBuilder({ page })
      .withTags(["wcag2a", "wcag2aa", "wcag21aa", "wcag22aa"])
      .analyze();
    results[screen] = report.violations.map((violation) => ({
      id: violation.id,
      impact: violation.impact,
      help: violation.help,
      nodes: violation.nodes.length
    }));
    for (const violation of report.violations) {
      if (violation.impact === "critical" || violation.impact === "serious") {
        blocking.push({
          screen,
          id: violation.id,
          impact: violation.impact,
          help: violation.help
        });
      }
    }
  }

  await page.goto("/");
  await expect(page.getByTestId("question")).toBeVisible();
  await page.getByTestId("ask-button").click();
  await expect(page.getByTestId("answer")).toBeVisible();
  await page.waitForTimeout(1200);
  await audit("ask");

  await page.waitForTimeout(1200);
  await page.getByTestId("nav-corpus").click();
  await expect(page.getByTestId("doc-count")).toBeVisible();
  await page.waitForTimeout(1200);
  await audit("corpus");

  await page.waitForTimeout(1200);
  await page.getByTestId("nav-eval").click();
  await page.getByTestId("eval-button").click();
  await expect(page.getByTestId("metrics")).toBeVisible({ timeout: 60_000 });
  await page.waitForTimeout(1200);
  await audit("eval");

  writeFileSync("../reports/wp2b-a11y.log", JSON.stringify(results, null, 2));
  expect(blocking, JSON.stringify(blocking, null, 2)).toEqual([]);
});
