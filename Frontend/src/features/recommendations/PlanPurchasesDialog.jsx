import { useState } from 'react';
import styles from './RecommendationsPage.module.css';
import { Button } from '../../components/Button.jsx';
import { Field } from '../../components/Field.jsx';
import { Modal } from '../../components/Modal.jsx';
import { formatDate } from '../../core/format.js';

const ORDER_FILE_TYPES =
  '.xlsx,.xls,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel';

function PlanResult({ run }) {
  const { recommendations, warnings, saved, backendResult } = run;
  return (
    <div className={`${styles.form} ${styles.result}`} aria-live="polite">
      <p>
        {saved ? 'Saved. ' : 'Preview only, nothing saved. '}
        Planned {formatDate(run.runDate)} – {formatDate(run.horizonEnd)}:{' '}
        <strong>
          {recommendations.length === 0
            ? 'stock covers every order and the forecast'
            : `${recommendations.length} purchase${recommendations.length === 1 ? '' : 's'} needed`}
        </strong>
        .
      </p>
      {backendResult ? (
        <p className={styles.muted}>
          Recommendations: {backendResult.created} new, {backendResult.updated} updated,{' '}
          {backendResult.removed} no longer needed, {backendResult.skipped} kept as decided.
          {backendResult.unknownSkus.length > 0
            ? ` Unknown SKUs: ${backendResult.unknownSkus.join(', ')}.`
            : ''}
        </p>
      ) : null}
      {recommendations.length > 0 ? (
        <ul className={styles.list}>
          {recommendations.map((item) => (
            <li key={`${item.sku}-${item.requiredBy}`} className={styles.item}>
              <div className={styles.head}>
                <h3 className={styles.title}>{item.sku}</h3>
                <strong>{item.quantity} pcs</strong>
              </div>
              <dl className={styles.facts}>
                <div>
                  <dt>Order on</dt>
                  <dd>{formatDate(item.orderDate)}</dd>
                </div>
                <div>
                  <dt>Required by</dt>
                  <dd>{formatDate(item.requiredBy)}</dd>
                </div>
              </dl>
              <p className={styles.reason}>{item.reason}</p>
            </li>
          ))}
        </ul>
      ) : null}
      {warnings.length > 0 ? (
        <div>
          <p className={styles.muted}>Warnings:</p>
          <ul>
            {warnings.map((warning) => (
              <li key={warning}>{warning}</li>
            ))}
          </ul>
        </div>
      ) : null}
    </div>
  );
}

/**
 * Upload an order file to the Planning service and show the purchases it recommends (FR-12 –
 * FR-15). Saved recommendations then appear on the page for approval.
 * @param {{ busy: boolean, error: (Error & { details?: string[] }) | null,
 *   onRun: (file: File, dryRun: boolean) => Promise<import('../../api/planning.js').PlanningRun | null>,
 *   onClose: () => void }} props
 */
export function PlanPurchasesDialog({ busy, error, onRun, onClose }) {
  const [file, setFile] = useState(/** @type {File | null} */ (null));
  const [dryRun, setDryRun] = useState(true);
  const [fileError, setFileError] = useState('');
  const [run, setRun] = useState(null);

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!file) {
      setFileError('Choose the order file.');
      return;
    }
    setFileError('');
    setRun(await onRun(file, dryRun));
  };

  return (
    <Modal
      title="Plan purchases"
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>{run ? 'Close' : 'Cancel'}</Button>
          <Button type="submit" form="plan-purchases" variant="primary" busy={busy}>
            {run ? 'Run again' : 'Calculate'}
          </Button>
        </>
      }
    >
      <form id="plan-purchases" className={styles.form} onSubmit={handleSubmit} noValidate>
        {error ? (
          <div className={styles.formError} role="alert">
            <p>{error.message}</p>
            {error.details?.length ? (
              <ul className={styles.details}>
                {error.details.map((detail) => (
                  <li key={detail}>{detail}</li>
                ))}
              </ul>
            ) : null}
          </div>
        ) : null}
        <Field
          label="Order file (Excel)"
          type="file"
          accept={ORDER_FILE_TYPES}
          hint="Columns: order number, SKU, product name, quantity, date of need. First row is a header."
          onChange={(event) => {
            setFile(event.target.files?.[0] ?? null);
            setRun(null);
          }}
          error={fileError}
        />
        <label className={styles.checkbox}>
          <input
            type="checkbox"
            checked={dryRun}
            onChange={(event) => setDryRun(event.target.checked)}
          />
          Preview only: calculate without saving recommendations
        </label>
      </form>
      {run ? <PlanResult run={run} /> : null}
    </Modal>
  );
}
