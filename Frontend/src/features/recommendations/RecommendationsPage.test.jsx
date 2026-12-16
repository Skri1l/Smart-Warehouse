import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderApp, signInAs } from '../../../tests/renderApp.jsx';
import { db } from '../../mocks/db.js';

const orderFile = () =>
  new File(['orders'], 'orders.xlsx', {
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
