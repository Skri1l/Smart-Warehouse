import { PLANNING_BASE, request } from './http.js';

/**
 * @typedef {{ sku: string, quantity: number, orderDate: string, requiredBy: string, reason: string }} PlannedPurchase
 * @typedef {{ created: number, updated: number, skipped: number, removed: number, unknownSkus: string[] }} PlanImportResult
 * @typedef {{ runDate: string, horizonEnd: string, saved: boolean, recommendations: PlannedPurchase[],
 *   warnings: string[], backendResult: PlanImportResult | null }} PlanningRun
 */

/**
 * Plan purchases from an order file (Planning service, `POST /planning`). The forecast fills the
 * days between orders; the recommendations are stored in the backend unless `dryRun` is set.
 * A `400` lists every invalid row in `ApiError.details`.
 * @param {File} file Excel order file: order number, SKU, product name, quantity, date of need.
 * @param {{ dryRun?: boolean }} [options]
 * @returns {Promise<PlanningRun>}
 */
export function runPlanning(file, { dryRun = false } = {}) {
  const body = new FormData();
  body.append('file', file);
  return request('POST', '/planning', { body, query: { dryRun }, base: PLANNING_BASE });
}
