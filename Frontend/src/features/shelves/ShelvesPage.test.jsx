import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { HttpResponse, http } from 'msw';
import { server } from '../../../tests/server.js';
import { renderApp, signInAs } from '../../../tests/renderApp.jsx';
import { db } from '../../mocks/db.js';

describe('ShelvesPage', () => {
  it('shows a single product per shelf in the seeded warehouse', async () => {
    signInAs('worker');
    renderApp('/shelves');
    const shelf = (await screen.findByRole('heading', { name: 'Shelf B-1' })).closest('article');
    expect(within(shelf).getByRole('link', { name: /Rice 1kg/ })).toBeInTheDocument();
    expect(screen.queryByText(/products on one shelf/)).not.toBeInTheDocument();
  });

  it('shows a warning when the backend reports two products on one shelf', async () => {
    const b1 = db.shelves.find((shelf) => shelf.label === 'B-1');
    const extra = { ...db.shelfStock.find((row) => row.shelfId === b1.id), id: 99, productId: 8 };
    server.use(http.get('/api/v1/shelf-stock', () => HttpResponse.json([...db.shelfStock, extra])));
    signInAs('worker');
    renderApp('/shelves');
    const shelf = (await screen.findByRole('heading', { name: 'Shelf B-1' })).closest('article');
    expect(within(shelf).getByRole('alert')).toHaveTextContent('2 products on one shelf.');
    expect(within(shelf).getByText('Mixed')).toBeInTheDocument();
  });

  it('hides shelf editing from workers', async () => {
    signInAs('worker');
    renderApp('/shelves');
    await screen.findByRole('heading', { name: 'Shelf B-1' });
    expect(screen.queryByRole('button', { name: 'Add shelf' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Connect camera' })).not.toBeInTheDocument();
  });

  it('creates a shelf on a new rack with a new product on it', async () => {
    signInAs('manager');
    renderApp('/shelves');
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Add shelf' }));
    const dialog = await screen.findByRole('dialog', { name: 'Add a shelf' });

    await user.selectOptions(within(dialog).getByLabelText('Rack'), 'New rack…');
    await user.type(within(dialog).getByLabelText('New rack label'), 'D');
    await user.type(within(dialog).getByLabelText('Shelf label'), 'D-1');
    await user.selectOptions(within(dialog).getByLabelText('Product on the shelf'), 'New product…');
    await user.type(within(dialog).getByLabelText('SKU'), 'COCA-COLA');
    await user.type(within(dialog).getByLabelText('Product name'), 'Coca-Cola can');
    await user.click(within(dialog).getByRole('button', { name: 'Create shelf' }));

    expect(await screen.findByRole('heading', { name: 'Rack D' })).toBeInTheDocument();
    const shelf = (await screen.findByRole('heading', { name: 'Shelf D-1' })).closest('article');
    expect(within(shelf).getByRole('link', { name: /Coca-Cola can/ })).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    const stock = db.shelfStock.find((row) => row.shelfId === db.shelves.at(-1).id);
    expect(stock).toMatchObject({ quantity: 1, status: 'ACTIVE' });
  });

  it('validates the shelf form without calling the server', async () => {
    signInAs('admin');
    renderApp('/shelves');
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Add shelf' }));
    const dialog = await screen.findByRole('dialog', { name: 'Add a shelf' });
    const shelvesBefore = db.shelves.length;
    await user.clear(within(dialog).getByLabelText('Capacity, pcs'));
    await user.click(within(dialog).getByRole('button', { name: 'Create shelf' }));
    expect(within(dialog).getByText('Name the shelf, e.g. A-1.')).toBeInTheDocument();
    expect(within(dialog).getByText('Enter a whole number above 0.')).toBeInTheDocument();
    expect(db.shelves).toHaveLength(shelvesBefore);
  });

  it('asks for a warehouse when the very first rack is created', async () => {
    db.warehouses.splice(0);
    db.racks.splice(0);
    db.shelves.splice(0);
    signInAs('admin');
    renderApp('/shelves');
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Add shelf' }));
    const dialog = await screen.findByRole('dialog', { name: 'Add a shelf' });
    await user.type(within(dialog).getByLabelText('Warehouse name'), 'Main');
    await user.type(within(dialog).getByLabelText('Warehouse address'), 'Minsk');
    await user.type(within(dialog).getByLabelText('New rack label'), 'A');
    await user.type(within(dialog).getByLabelText('Shelf label'), 'A-1');
    await user.click(within(dialog).getByRole('button', { name: 'Create shelf' }));
    expect(await screen.findByRole('heading', { name: 'Shelf A-1' })).toBeInTheDocument();
    expect(db.warehouses).toEqual([{ id: 1, name: 'Main', address: 'Minsk' }]);
  });

  it('connects a camera to a shelf that has none', async () => {
    signInAs('admin');
    renderApp('/shelves');
    const user = userEvent.setup();
    const free = db.shelves.find(
      (shelf) => !db.devices.some((device) => device.shelfId === shelf.id),
    );
    const card = (await screen.findByRole('heading', { name: `Shelf ${free.label}` })).closest(
      'article',
    );
    await user.click(within(card).getByRole('button', { name: 'Connect camera' }));
    const dialog = await screen.findByRole('dialog', { name: 'Register a shelf camera' });
    const key = within(dialog).getByLabelText('Device key').value;
    await user.click(within(dialog).getByRole('button', { name: 'Register' }));
    const done = await screen.findByRole('dialog', { name: 'Camera registered' });
    expect(
      within(done).getByText(new RegExp(`--shelf-id ${free.id} --device-key ${key}`)),
    ).toBeInTheDocument();
    await user.click(within(done).getByRole('button', { name: 'Done' }));
    expect(await within(card).findByText(new RegExp(key))).toBeInTheDocument();
  });
});
