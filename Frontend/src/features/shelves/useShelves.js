import { useCallback } from 'react';
import { createDevice } from '../../api/devices.js';
import { createProduct } from '../../api/products.js';
import { loadStockSnapshot } from '../../api/snapshot.js';
import { createShelfStock } from '../../api/stock.js';
import { createRack, createShelf, createWarehouse, listWarehouses } from '../../api/warehouses.js';
import { POLL_INTERVAL_MS, useResource } from '../../hooks/useResource.js';
import { useMutation } from '../../hooks/useMutation.js';
import { groupShelvesByRack } from '../../core/stock.js';
import { NEW_OPTION } from '../../core/validation.js';

/**
 * Create a shelf with whatever it needs that does not exist yet, in the order the backend
 * requires: warehouse -> rack -> shelf -> product -> stock record. A failure stops the chain;
 * what was already created stays and shows up after the reload.
 * @param {import('./AddShelfDialog.jsx').ShelfForm} form
 * @param {import('../../api/types.js').Warehouse | null} warehouse
 * @returns {Promise<number>} Id of the new shelf.
 */
async function createShelfWithParts(form, warehouse) {
  let rackId = Number(form.rackId);
  if (form.rackId === NEW_OPTION) {
    const warehouseId =
      warehouse?.id ??
      (await createWarehouse({
        name: form.warehouseName.trim(),
        address: form.warehouseAddress.trim(),
      }));
    rackId = await createRack(warehouseId, form.rackLabel.trim());
  }
  const shelfId = await createShelf({
    label: form.label.trim(),
    capacity: Number(form.capacity),
    rackId,
  });
  if (form.productId) {
    const productId =
      form.productId === NEW_OPTION
        ? await createProduct({ sku: form.sku.trim(), name: form.productName.trim() })
        : Number(form.productId);
    await createShelfStock({
      shelfId,
      productId,
      quantity: Number(form.quantity),
      expirationDate: form.expirationDate,
    });
  }
  return shelfId;
}

/** Racks with their shelves, contents, fill level and camera, refreshed by polling. */
export function useShelves() {
  const loader = useCallback(async () => {
    const [snapshot, warehouses] = await Promise.all([loadStockSnapshot(), listWarehouses()]);
    return { snapshot, warehouses };
  }, []);
  const { data, error, loading, reload } = useResource(loader, { pollMs: POLL_INTERVAL_MS });
  const mutation = useMutation();

  const act = async (key, action) => {
    const ok = await mutation.run(key, action);
    if (ok) await reload();
    return ok;
  };

  const warehouse = data?.warehouses[0] ?? null;
  return {
    racks: data ? groupShelvesByRack(data.snapshot) : [],
    rackOptions: data?.snapshot.racks ?? [],
    products: data?.snapshot.products ?? [],
    warehouse,
    error: data ? null : error,
    loading: loading && !data,
    reload,
    busyKey: mutation.busyKey,
    actionError: mutation.error,
    clearActionError: mutation.clearError,
    /** @param {import('./AddShelfDialog.jsx').ShelfForm} form */
    addShelf: (form) => act('add-shelf', () => createShelfWithParts(form, warehouse)),
    /** @param {{ deviceKey: string, shelfId: number }} device */
    connectCamera: (device) => act('connect-camera', () => createDevice(device)),
  };
}
