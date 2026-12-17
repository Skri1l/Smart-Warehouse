import { http } from './http.js';

/** @returns {Promise<import('./types.js').ShelfStock[]>} */
export const listShelfStock = () => http.get('/shelf-stock');

/** @param {number} productId @returns {Promise<import('./types.js').ShelfStock[]>} */
export const listStockByProduct = (productId) => http.get(`/shelf-stock/product/${productId}`);

/** @returns {Promise<import('./types.js').StockMovement[]>} */
export const listStockMovements = () => http.get('/stock-movements');

/** @param {number} productId @returns {Promise<import('./types.js').StockMovement[]>} */
export const listMovementsByProduct = (productId) =>
  http.get(`/stock-movements/product/${productId}`);

/**
 * Put a product on a shelf. Camera recognition updates this record, so a shelf with a camera
 * needs exactly one.
 * @param {{ shelfId: number, productId: number, quantity: number, expirationDate: string }} row
 * @returns {Promise<number>} Id of the created stock record.
 */
export const createShelfStock = (row) => http.post('/shelf-stock', row);
