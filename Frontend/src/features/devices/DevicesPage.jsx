import { useState } from 'react';
import styles from '../recommendations/RecommendationsPage.module.css';
import { useDevices } from './useDevices.js';
import { Badge } from '../../components/Badge.jsx';
import { Button } from '../../components/Button.jsx';
import { Card, PageHeader } from '../../components/Card.jsx';
import { DataTable } from '../../components/DataTable.jsx';
import { StateView } from '../../components/StateView.jsx';
import { formatRelative } from '../../core/format.js';
import { RegisterDeviceDialog } from './RegisterDeviceDialog.jsx';

/** Admin view of shelf cameras and their heartbeat. */
export default function DevicesPage() {
  const devices = useDevices();
  const [registering, setRegistering] = useState(false);
  const { busyKey } = devices;

  const columns = [
    { key: 'key', header: 'Device', primary: true, render: (row) => <code>{row.deviceKey}</code> },
    { key: 'shelf', header: 'Shelf', render: (row) => row.shelfLabel },
    { key: 'seen', header: 'Last seen', render: (row) => formatRelative(row.lastSeenAt) },
    {
      key: 'status',
      header: 'Status',
      render: (row) =>
        row.status === 'ACTIVE' ? <Badge tone="ok">Active</Badge> : <Badge>Inactive</Badge>,
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'end',
      render: (row) => (
        <Button
          variant={row.status === 'ACTIVE' ? 'danger' : 'secondary'}
          busy={busyKey === `toggle-${row.id}`}
          disabled={busyKey !== null}
          onClick={() => devices.toggle(row)}
        >
          {row.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
        </Button>
      ),
    },
  ];

  const close = () => {
    devices.clearActionError();
    setRegistering(false);
  };

  return (
    <>
      <PageHeader
        title="Devices"
        subtitle="Cameras that photograph shelves and push images to the server."
        actions={
          <Button variant="primary" icon="plus" onClick={() => setRegistering(true)}>
            Register camera
          </Button>
        }
      />
      {devices.actionError && !registering ? (
        <p className={styles.formError} role="alert">
          {devices.actionError.message}
        </p>
      ) : null}
      <Card flush>
        <StateView
          loading={devices.loading}
          error={devices.error}
          onRetry={devices.reload}
          empty={devices.rows.length === 0}
          emptyText="No cameras registered yet."
        >
          <DataTable
            caption="Devices"
            columns={columns}
            rows={devices.rows}
            rowKey={(row) => row.id}
          />
        </StateView>
      </Card>
      {registering ? (
        <RegisterDeviceDialog
          shelves={devices.freeShelves}
          busy={busyKey === 'register'}
          error={devices.actionError}
          onClose={close}
          onSave={devices.register}
        />
      ) : null}
    </>
  );
}
