import { test, expect } from '@playwright/test'
import { readFileSync } from 'fs'
import { dirname, join } from 'path'
import { fileURLToPath } from 'url'

const __filename = fileURLToPath(import.meta.url)
const __dirname = dirname(__filename)

// ── Helpers ─────────────────────────────────────────────────────────────────

/** Click the "Demo" toolbar button and wait for shapes to render. */
async function loadDemo(page: import('@playwright/test').Page) {
  await page.getByRole('button', { name: 'Demo' }).click()
  // Wait for at least one shape node to appear on the canvas
  await page.locator('.shape-node').first().waitFor({ state: 'visible', timeout: 5000 })
}

// ── Tests ───────────────────────────────────────────────────────────────────

test.describe('RDF Visual Editor', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/')
  })

  // ── Empty state ─────────────────────────────────────────────────────────

  test('shows empty state on initial load', async ({ page }) => {
    await expect(page.locator('.empty-hint')).toBeVisible()
    await expect(page.locator('.empty-title')).toHaveText('No shapes yet')
    await expect(page.locator('.stats-text')).toContainText('0 shapes')
    await expect(page.locator('.stats-text')).toContainText('0 enums')
  })

  // ── Demo loading ────────────────────────────────────────────────────────

  test('loads demo ontology with shapes and enumerations', async ({ page }) => {
    await loadDemo(page)

    // Stats should update
    await expect(page.locator('.stats-text')).toContainText('2 shapes')
    await expect(page.locator('.stats-text')).toContainText('1 enums')

    // Shape nodes should appear with correct names
    await expect(page.locator('.shape-node .node-title', { hasText: 'Person' })).toBeVisible()
    await expect(page.locator('.shape-node .node-title', { hasText: 'Address' })).toBeVisible()

    // Enumeration node should appear
    await expect(page.locator('.enum-node .node-title', { hasText: 'Status' })).toBeVisible()

    // Empty state should disappear
    await expect(page.locator('.empty-hint')).not.toBeVisible()
  })

  test('demo shapes show properties', async ({ page }) => {
    await loadDemo(page)

    // PersonShape should have property rows
    const personNode = page.locator('.shape-node', { hasText: 'Person' })
    await expect(personNode.locator('.prop-row')).toHaveCount(6)
    await expect(personNode.locator('.prop-name', { hasText: 'name' })).toBeVisible()
  })

  test('demo enumeration shows members', async ({ page }) => {
    await loadDemo(page)

    const statusNode = page.locator('.enum-node', { hasText: 'Status' })
    await expect(statusNode.locator('.member-row')).toHaveCount(3)
  })

  // ── Add shape ───────────────────────────────────────────────────────────

  test('adds a new shape via toolbar', async ({ page }) => {
    await page.getByRole('button', { name: 'Shape' }).click()

    await expect(page.locator('.stats-text')).toContainText('1 shapes')
    // A new shape node should appear on the canvas
    await expect(page.locator('.shape-node')).toHaveCount(1)
    // Sidebar should open (node is auto-selected on add)
    await expect(page.locator('.sidebar')).toBeVisible()
  })

  // ── Add enumeration ─────────────────────────────────────────────────────

  test('adds a new enumeration via toolbar', async ({ page }) => {
    await page.getByRole('button', { name: 'Enum' }).click()

    await expect(page.locator('.stats-text')).toContainText('1 enums')
    await expect(page.locator('.enum-node')).toHaveCount(1)
    await expect(page.locator('.sidebar')).toBeVisible()
  })

  // ── Node selection ──────────────────────────────────────────────────────

  test('clicking a shape node opens the editor sidebar', async ({ page }) => {
    await loadDemo(page)

    // Click on the Person shape node
    const personNode = page.locator('.shape-node', { hasText: 'Person' })
    await personNode.dblclick()

    // Sidebar should appear with shape editor
    await expect(page.locator('.sidebar')).toBeVisible()
    await expect(page.locator('.sidebar .editor-title')).toHaveText('Person')
  })

  test('clicking a enum node opens the enum editor sidebar', async ({ page }) => {
    await loadDemo(page)

    const statusNode = page.locator('.enum-node', { hasText: 'Status' })
    await statusNode.dblclick()

    await expect(page.locator('.sidebar')).toBeVisible()
    await expect(page.locator('.sidebar .editor-title')).toHaveText('Status')
  })

  // ── Shape editing ───────────────────────────────────────────────────────

  test('editing shape name updates the node on canvas', async ({ page }) => {
    await page.getByRole('button', { name: 'Shape' }).click()
    await expect(page.locator('.sidebar')).toBeVisible()

    // Clear the name input and type a new name
    const nameInput = page.locator('.sidebar .form-input').first()
    await nameInput.clear()
    await nameInput.fill('Customer')
    await nameInput.press('Tab') // trigger change event

    // The shape node title should update
    await expect(page.locator('.shape-node .node-title')).toHaveText('Customer')
  })

  // ── Export ──────────────────────────────────────────────────────────────

  test('export downloads a .ttl file', async ({ page }) => {
    await loadDemo(page)

    // Listen for the download event
    const downloadPromise = page.waitForEvent('download')
    await page.locator('.toolbar-btn-export').click()
    const download = await downloadPromise

    expect(download.suggestedFilename()).toBe('ontology.ttl')
  })

  // ── Import from file ───────────────────────────────────────────────────

  test('imports a .ttl file via file input', async ({ page }) => {
    const samplePath = join(__dirname, '..', 'public', 'sample-ontology.ttl')
    const content = readFileSync(samplePath, 'utf-8')

    // Set the file on the hidden input
    const fileInput = page.locator('input[type="file"]')
    await fileInput.setInputFiles({
      name: 'test-ontology.ttl',
      mimeType: 'text/turtle',
      buffer: Buffer.from(content),
    })

    // Wait for shapes to render
    await page.locator('.shape-node').first().waitFor({ state: 'visible', timeout: 5000 })
    await expect(page.locator('.stats-text')).toContainText('2 shapes')
    await expect(page.locator('.stats-text')).toContainText('1 enums')
  })

  // ── Clear ───────────────────────────────────────────────────────────────

  test('clears the canvas after confirmation', async ({ page }) => {
    await loadDemo(page)

    // Accept the confirm dialog
    page.on('dialog', dialog => dialog.accept())

    await page.getByRole('button', { name: 'Clear' }).click()

    await expect(page.locator('.stats-text')).toContainText('0 shapes')
    await expect(page.locator('.stats-text')).toContainText('0 enums')
    await expect(page.locator('.empty-hint')).toBeVisible()
  })

  test('clear does nothing when canvas is already empty', async ({ page }) => {
    // Should not show a confirm dialog if nothing to clear
    let dialogShown = false
    page.on('dialog', () => { dialogShown = true })

    await page.getByRole('button', { name: 'Clear' }).click()

    // Brief wait to ensure no dialog appeared
    await page.waitForTimeout(200)
    expect(dialogShown).toBe(false)
    await expect(page.locator('.empty-hint')).toBeVisible()
  })

  // ── Add property ────────────────────────────────────────────────────────

  test('adds a property to a shape', async ({ page }) => {
    await page.getByRole('button', { name: 'Shape' }).click()
    await expect(page.locator('.sidebar')).toBeVisible()

    // Initially no properties shown on the node
    await expect(page.locator('.shape-node .no-props')).toBeVisible()

    // Click "+ Add" in the properties section
    await page.locator('.sidebar').getByText('+ Add', { exact: true }).click()

    // Property should appear in both sidebar and node
    await expect(page.locator('.shape-node .prop-row')).toHaveCount(1)
  })

  // ── Multiple shapes ─────────────────────────────────────────────────────

  test('can add multiple shapes and enumerations', async ({ page }) => {
    await page.getByRole('button', { name: 'Shape' }).click()
    // Click on canvas to deselect
    await page.locator('.canvas-area').click({ position: { x: 10, y: 10 } })
    await page.getByRole('button', { name: 'Shape' }).click()
    await page.locator('.canvas-area').click({ position: { x: 10, y: 10 } })
    await page.getByRole('button', { name: 'Enum' }).click()

    await expect(page.locator('.stats-text')).toContainText('2 shapes')
    await expect(page.locator('.stats-text')).toContainText('1 enums')
  })
})
