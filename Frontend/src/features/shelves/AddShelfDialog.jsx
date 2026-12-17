import { useState } from 'react';
import styles from '../recommendations/RecommendationsPage.module.css';
import { Button } from '../../components/Button.jsx';
import { Field } from '../../components/Field.jsx';
import { Modal } from '../../components/Modal.jsx';
import { NEW_OPTION, isValid, validateShelf } from '../../core/validation.js';
import { toIsoDate } from '../../core/format.js';

/**
 * @typedef {{ needsWarehouse: boolean, warehouseName: string, warehouseAddress: string,
 *   rackId: string, rackLabel: string, label: string, capacity: string, productId: string,
 *   sku: string, productName: string, quantity: string, expirationDate: string }} ShelfForm
 */

const inOneYear = () => {
  const date = new Date();
  date.setFullYear(date.getFullYear() + 1);
  return toIsoDate(date);
};

/**
 * Create a shelf from the UI: picks or creates its rack (and the warehouse on the very first
 * run) and optionally puts a product on it, which camera recognition needs.
 * @param {{ racks: import('../../api/types.js').Rack[],
 *   products: import('../../api/types.js').Product[], hasWarehouse: boolean, busy: boolean,
 *   error: Error | null, onSave: (form: ShelfForm) => void, onClose: () => void }} props
 */
export function AddShelfDialog({ racks, products, hasWarehouse, busy, error, onSave, onClose }) {
  const [form, setForm] = useState(
    /** @type {ShelfForm} */ ({
      needsWarehouse: !hasWarehouse,
      warehouseName: '',
      warehouseAddress: '',
      rackId: racks[0] ? String(racks[0].id) : NEW_OPTION,
      rackLabel: '',
      label: '',
      capacity: '20',
      productId: products[0] ? String(products[0].id) : NEW_OPTION,
      sku: '',
      productName: '',
      quantity: '1',
      expirationDate: inOneYear(),
    }),
  );
  const [errors, setErrors] = useState({});
  const set = (field) => (event) => setForm({ ...form, [field]: event.target.value });

  const newRack = form.rackId === NEW_OPTION;
  const needsWarehouse = newRack && !hasWarehouse;

  const handleSubmit = (event) => {
    event.preventDefault();
    const values = { ...form, needsWarehouse };
    const next = validateShelf(values);
    setErrors(next);
    if (isValid(next)) onSave(values);
  };

  return (
    <Modal
      title="Add a shelf"
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" form="add-shelf" variant="primary" busy={busy}>
            Create shelf
          </Button>
        </>
      }
    >
      <form id="add-shelf" className={styles.form} onSubmit={handleSubmit} noValidate>
        {error ? (
          <p className={styles.formError} role="alert">
            {error.message}
          </p>
        ) : null}
        <Field as="select" label="Rack" value={form.rackId} onChange={set('rackId')}>
          {racks.map((rack) => (
            <option key={rack.id} value={rack.id}>
              Rack {rack.label}
            </option>
          ))}
          <option value={NEW_OPTION}>New rack…</option>
        </Field>
        {newRack ? (
          <Field
            label="New rack label"
            placeholder="A"
            value={form.rackLabel}
            onChange={set('rackLabel')}
            error={errors.rackLabel}
          />
        ) : null}
        {needsWarehouse ? (
          <>
            <Field
              label="Warehouse name"
              hint="There is no warehouse yet: it is created together with the first rack."
              placeholder="Main warehouse"
              value={form.warehouseName}
              onChange={set('warehouseName')}
              error={errors.warehouseName}
            />
            <Field
              label="Warehouse address"
              placeholder="Minsk"
              value={form.warehouseAddress}
              onChange={set('warehouseAddress')}
              error={errors.warehouseAddress}
            />
          </>
        ) : null}
        <Field
          label="Shelf label"
          placeholder="A-1"
          value={form.label}
          onChange={set('label')}
          error={errors.label}
        />
        <Field
          label="Capacity, pcs"
          type="number"
          inputMode="numeric"
          min="1"
          value={form.capacity}
          onChange={set('capacity')}
          error={errors.capacity}
        />
        <Field
          as="select"
          label="Product on the shelf"
          hint="A camera counts one product per shelf and updates this stock record."
          value={form.productId}
          onChange={set('productId')}
        >
          {products.map((product) => (
            <option key={product.id} value={product.id}>
              {product.name} ({product.sku})
            </option>
          ))}
          <option value={NEW_OPTION}>New product…</option>
          <option value="">Leave the shelf empty</option>
        </Field>
        {form.productId === NEW_OPTION ? (
          <>
            <Field
              label="SKU"
              autoCapitalize="characters"
              placeholder="COCA-COLA"
              value={form.sku}
              onChange={set('sku')}
              error={errors.sku}
            />
            <Field
              label="Product name"
              placeholder="Coca-Cola can 0.33 l"
              value={form.productName}
              onChange={set('productName')}
              error={errors.productName}
            />
          </>
        ) : null}
        {form.productId ? (
          <>
            <Field
              label="Quantity now, pcs"
              type="number"
              inputMode="numeric"
              min="1"
              value={form.quantity}
              onChange={set('quantity')}
              error={errors.quantity}
            />
            <Field
              label="Best before"
              type="date"
              value={form.expirationDate}
              onChange={set('expirationDate')}
              error={errors.expirationDate}
            />
          </>
        ) : null}
      </form>
    </Modal>
  );
}
