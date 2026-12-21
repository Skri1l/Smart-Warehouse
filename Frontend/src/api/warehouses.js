import { http } from './http.js';

/** @returns {Promise<import('./types.js').Warehouse[]>} */
export const listWarehouses = () => http.get('/warehouses');

/** @returns {Promise<import('./types.js').Rack[]>} */
export const listRacks = () => http.get('/racks');

/** @returns {Promise<import('./types.js').Shelf[]>} */
export const listShelves = () => http.get('/shelves');

/**
 * @param {{ name: string, address: string }} warehouse
 * @returns {Promise<number>} Id of the created warehouse.
 */
export const createWarehouse = (warehouse) => http.post('/warehouses', warehouse);

/**
 * @param {number} warehouseId
 * @param {string} label
 * @returns {Promise<number>} Id of the created rack.
 */
export const createRack = (warehouseId, label) =>
  http.post(`/racks/warehouse/${warehouseId}`, { label, warehouseId });

/**
 * @param {{ label: string, capacity: number, rackId: number }} shelf
 * @returns {Promise<number>} Id of the created shelf.
 */
export const createShelf = (shelf) => http.post('/shelves', shelf);
