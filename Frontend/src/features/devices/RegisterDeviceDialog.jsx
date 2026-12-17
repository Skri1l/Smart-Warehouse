import { useState } from 'react';
import styles from '../recommendations/RecommendationsPage.module.css';
import { Button } from '../../components/Button.jsx';
import { Field } from '../../components/Field.jsx';
import { Modal } from '../../components/Modal.jsx';
import { isValid, validateDevice } from '../../core/validation.js';

/** A device key the agent accepts, derived from the shelf label: "A-1" -> "shelf-a-1-cam". */
export function suggestDeviceKey(shelf) {
  const slug = (shelf?.label ?? '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
  return slug ? `shelf-${slug}-cam`.slice(0, 64) : '';
}

/** Address the shelf agent posts to: this site's API (same origin as the UI, ADR-0011). */
const apiUrl = () => `${window.location.origin}/api/v1`;

function CommandBlock({ label, text }) {
  return (
    <div className={styles.command}>
      <p className={styles.muted}>{label}</p>
      <pre>
        <code>{text}</code>
      </pre>
    </div>
  );
}

/**
 * What to run on the Raspberry Pi or a PC once the camera is registered. The agent signs in as
 * a user (SW_USERNAME / SW_PASSWORD, Device/USER_GUIDE.md section 4.6).
 */
function CameraSetup({ deviceKey, shelf }) {
  const url = apiUrl();
  return (
    <div className={styles.form}>
      <p>
        Camera <code>{deviceKey}</code> is registered on shelf <strong>{shelf.label}</strong> (id{' '}
        {shelf.id}). Start the shelf agent with this key; it signs in with a user that has access to
        this company.
      </p>
      <CommandBlock
        label="PC emulator (Device folder), replays the demo photos:"
        text={
          `python -m shelf_agent emulate --scenario scenarios/demo/scenario.toml ` +
          `--base-url ${url} --shelf-id ${shelf.id} --device-key ${deviceKey}`
        }
      />
      <CommandBlock
        label="Raspberry Pi, config/device.toml:"
        text={
          `[backend]\nbase_url = "${url}"\nprotocol = "device-images"\ntimeout_s = 210\n\n` +
          `[device]\nshelf_id = ${shelf.id}`
        }
      />
      <CommandBlock
        label="Environment of the agent (both cases):"
        text={`SW_DEVICE_KEY=${deviceKey}\nSW_USERNAME=<user>\nSW_PASSWORD=<password>`}
      />
    </div>
  );
}

/**
 * Register a shelf camera (FR-04), then show how to start the agent for it.
 * @param {{ shelves: import('../../api/types.js').Shelf[], busy: boolean, error: Error | null,
 *   onSave: (device: { deviceKey: string, shelfId: number }) => Promise<boolean>,
 *   onClose: () => void }} props
 */
export function RegisterDeviceDialog({ shelves, busy, error, onSave, onClose }) {
  const [shelfId, setShelfId] = useState(shelves[0] ? String(shelves[0].id) : '');
  const [deviceKey, setDeviceKey] = useState(suggestDeviceKey(shelves[0]));
  const [keyEdited, setKeyEdited] = useState(false);
  const [errors, setErrors] = useState({});
  const [registered, setRegistered] = useState(
    /** @type {{ deviceKey: string, shelf: object } | null} */ (null),
  );

  const chooseShelf = (value) => {
    setShelfId(value);
    if (!keyEdited) {
      setDeviceKey(suggestDeviceKey(shelves.find((shelf) => String(shelf.id) === value)));
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    const next = validateDevice({ deviceKey, shelfId });
    setErrors(next);
    if (!isValid(next)) return;
    const shelf = shelves.find((item) => String(item.id) === shelfId);
    if (await onSave({ deviceKey, shelfId: Number(shelfId) })) setRegistered({ deviceKey, shelf });
  };

  if (registered) {
    return (
      <Modal
        title="Camera registered"
        onClose={onClose}
        footer={
          <Button variant="primary" onClick={onClose}>
            Done
          </Button>
        }
      >
        <CameraSetup deviceKey={registered.deviceKey} shelf={registered.shelf} />
      </Modal>
    );
  }

  return (
    <Modal
      title="Register a shelf camera"
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" form="register-device" variant="primary" busy={busy}>
            Register
          </Button>
        </>
      }
    >
      <form id="register-device" className={styles.form} onSubmit={handleSubmit} noValidate>
        {error ? (
          <p className={styles.formError} role="alert">
            {error.message}
          </p>
        ) : null}
        <Field
          as="select"
          label="Shelf"
          value={shelfId}
          onChange={(event) => chooseShelf(event.target.value)}
          error={errors.shelfId}
          disabled={shelves.length <= 1}
        >
          {shelves.length === 0 ? <option value="">Every shelf already has a camera</option> : null}
          {shelves.map((shelf) => (
            <option key={shelf.id} value={shelf.id}>
              Shelf {shelf.label}
            </option>
          ))}
        </Field>
        <Field
          label="Device key"
          autoCapitalize="none"
          placeholder="shelf-b3-cam"
          hint="The shelf agent sends this key (SW_DEVICE_KEY)."
          value={deviceKey}
          onChange={(event) => {
            setKeyEdited(true);
            setDeviceKey(event.target.value.trim());
          }}
          error={errors.deviceKey}
        />
      </form>
    </Modal>
  );
}
