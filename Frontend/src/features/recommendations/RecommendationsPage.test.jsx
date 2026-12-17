import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { File as NodeFile } from 'node:buffer';
import { renderApp, signInAs } from '../../../tests/renderApp.jsx';
import { db } from '../../mocks/db.js';

// Node's File, not jsdom's: Node 20's fetch cannot stream a jsdom File inside FormData, so the
// multipart body never ends and the mocked Planning call hangs (Node 24 copes with either).
const orderFile = () =>
  new NodeFile(['orders'], 'orders.xlsx', {
    type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  });

async function openPlanDialog() {
  signInAs('manager');
  renderApp('/recommendations');
  const user = userEvent.setup();
  await user.click(await screen.findByRole('button', { name: 'Plan purchases' }));
  return { user, dialog: await screen.findByRole('dialog', { name: 'Plan purchases' }) };
}

describe('RecommendationsPage planning', () => {
  it('asks for the order file before calling Planning', async () => {
    const { user, dialog } = await openPlanDialog();
    await user.click(within(dialog).getByRole('button', { name: 'Calculate' }));
    expect(within(dialog).getByText('Choose the order file.')).toBeInTheDocument();
  });

  it('previews the plan without saving it', async () => {
    const { user, dialog } = await openPlanDialog();
    const before = db.recommendations.length;
    await user.upload(within(dialog).getByLabelText('Order file (Excel)'), orderFile());
    await user.click(within(dialog).getByRole('button', { name: 'Calculate' }));
    expect(await within(dialog).findByText(/Preview only, nothing saved/)).toBeInTheDocument();
    expect(within(dialog).getAllByText(/mock plan from/).length).toBeGreaterThan(0);
    expect(db.recommendations).toHaveLength(before);
  });

  it('saves the plan and lists the new recommendations', async () => {
    const { user, dialog } = await openPlanDialog();
    const before = db.recommendations.length;
    await user.upload(within(dialog).getByLabelText('Order file (Excel)'), orderFile());
    await user.click(within(dialog).getByLabelText(/Preview only/));
    await user.click(within(dialog).getByRole('button', { name: 'Calculate' }));
    expect(await within(dialog).findByText(/^Saved\./)).toBeInTheDocument();
    expect(db.recommendations.length).toBeGreaterThan(before);
    await user.click(within(dialog).getAllByRole('button', { name: 'Close' }).at(-1));
    expect((await screen.findAllByText(/mock plan from/)).length).toBeGreaterThan(0);
  });
});
