import { useState } from 'react';
import { Link } from 'react-router-dom';
import styles from './ShelvesPage.module.css';
import formStyles from '../recommendations/RecommendationsPage.module.css';
import { AddShelfDialog } from './AddShelfDialog.jsx';
import { useShelves } from './useShelves.js';
import { RegisterDeviceDialog } from '../devices/RegisterDeviceDialog.jsx';
import { Badge } from '../../components/Badge.jsx';
import { Button } from '../../components/Button.jsx';
import { PageHeader } from '../../components/Card.jsx';
import { Icon } from '../../components/Icon.jsx';
import { StateView } from '../../components/StateView.jsx';
import { formatPercent, formatRelative } from '../../core/format.js';
import { hasRole, useAuth } from '../../hooks/useAuth.jsx';

const LEVEL_BADGES = {
  empty: { tone: 'danger', text: 'Empty' },
  low: { tone: 'warn', text: 'Low' },
  ok: { tone: 'ok', text: 'OK' },
  full: { tone: 'info', text: 'Full' },
};

function ShelfCard({ view, onConnectCamera }) {
  const { shelf, product, mixedProducts, quantity, fillRatio, level, device } = view;
  const inactive = shelf.status === 'INACTIVE';
  const mixed = mixedProducts.length > 0;
  let badge = LEVEL_BADGES[level];
  if (inactive) badge = { tone: 'neutral', text: 'Inactive' };
  if (mixed) badge = { tone: 'danger', text: 'Mixed' };

  return (
    <article className={`${styles.shelf} ${inactive ? styles.inactive : ''}`}>
      <header className={styles.shelfHeader}>
        <h3>Shelf {shelf.label}</h3>
        <Badge tone={badge.tone}>{badge.text}</Badge>
      </header>

      {product ? (
        <Link to={`/products/${product.id}`} className={styles.product}>
          <span>{product.name}</span>
          <span className={styles.sku}>{product.sku}</span>
        </Link>
      ) : null}
      {!product && !mixed ? <p className={styles.muted}>No product on this shelf.</p> : null}
      {mixed ? (
        <div className={styles.mixed} role="alert">
          <p>
            <strong>{mixedProducts.length} products on one shelf.</strong> The camera only counts
            items, so it cannot tell them apart and the count below is unreliable. Keep one product
            per shelf.
          </p>
          <ul>
            {mixedProducts.map((item) => (
              <li key={item.id}>
                <Link to={`/products/${item.id}`}>{item.name}</Link>
              </li>
            ))}
          </ul>
        </div>
      ) : null}

      <div
        className={styles.meter}
        role="meter"
        aria-label={`Shelf ${shelf.label} fill level`}
        aria-valuemin={0}
        aria-valuemax={shelf.capacity}
        aria-valuenow={Math.min(quantity, shelf.capacity)}
        aria-valuetext={`${quantity} of ${shelf.capacity} units, ${formatPercent(fillRatio)}`}
      >
        <span
          className={`${styles.meterFill} ${styles[level]}`}
          style={{ width: `${fillRatio * 100}%` }}
        />
      </div>
      <p className={styles.capacity}>
        {quantity} / {shelf.capacity} pcs · {formatPercent(fillRatio)}
      </p>

      <footer className={styles.device}>
        <Icon name="camera" size={16} />
        {device ? (
          <span>
            {device.deviceKey} · {device.status === 'ACTIVE' ? 'seen ' : 'inactive, seen '}
            {formatRelative(device.lastSeenAt)}
          </span>
        ) : (
          <span>No camera connected</span>
        )}
        {!device && onConnectCamera ? (
          <Button
            variant="ghost"
            icon="plus"
            className={styles.connect}
            onClick={() => onConnectCamera(shelf)}
          >
            Connect camera
          </Button>
        ) : null}
      </footer>
    </article>
  );
}

/** Racks and shelves with what is on them and how full they are (Milestone 5 shelf/stock view). */
export default function ShelvesPage() {
  const shelves = useShelves();
  const { racks, warehouse, error, loading, reload, busyKey } = shelves;
  const { user } = useAuth();
  const canEdit = hasRole(user, ['MANAGER', 'ADMIN']);
  const canConnect = hasRole(user, ['ADMIN']);
  const [adding, setAdding] = useState(false);
  const [cameraShelf, setCameraShelf] = useState(null);

  const close = () => {
    shelves.clearActionError();
    setAdding(false);
    setCameraShelf(null);
  };

  return (
    <>
      <PageHeader
        title="Shelves"
        subtitle={warehouse ? warehouse.name : undefined}
        actions={
          canEdit ? (
            <Button
              variant="primary"
              icon="plus"
              disabled={loading}
              onClick={() => setAdding(true)}
            >
              Add shelf
            </Button>
          ) : undefined
        }
      />
      {shelves.actionError && !adding && !cameraShelf ? (
        <p className={formStyles.formError} role="alert">
          {shelves.actionError.message}
        </p>
      ) : null}
      <StateView
        loading={loading}
        error={error}
        onRetry={reload}
        empty={racks.length === 0}
        emptyText={canEdit ? 'No racks yet. Add the first shelf.' : 'No racks configured yet.'}
      >
        {racks.map(({ rack, shelves }) => (
          <section key={rack.id} className={styles.rack} aria-labelledby={`rack-${rack.id}`}>
            <h2 id={`rack-${rack.id}`}>Rack {rack.label}</h2>
            <div className={styles.grid}>
              {shelves.map((view) => (
                <ShelfCard
                  key={view.shelf.id}
                  view={view}
                  onConnectCamera={canConnect ? setCameraShelf : undefined}
                />
              ))}
            </div>
          </section>
        ))}
      </StateView>
      {adding ? (
        <AddShelfDialog
          racks={shelves.rackOptions}
          products={shelves.products}
          hasWarehouse={warehouse !== null}
          busy={busyKey === 'add-shelf'}
          error={shelves.actionError}
          onClose={close}
          onSave={async (form) => {
            if (await shelves.addShelf(form)) setAdding(false);
          }}
        />
      ) : null}
      {cameraShelf ? (
        <RegisterDeviceDialog
          shelves={[cameraShelf]}
          busy={busyKey === 'connect-camera'}
          error={shelves.actionError}
          onClose={close}
          onSave={shelves.connectCamera}
        />
      ) : null}
    </>
  );
}
