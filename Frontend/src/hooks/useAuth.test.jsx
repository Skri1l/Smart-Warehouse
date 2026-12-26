import { StrictMode } from 'react';
import { describe, expect, it } from 'vitest';
import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { HttpResponse, delay, http } from 'msw';
import { AuthProvider, useAuth } from './useAuth.jsx';
import { server } from '../../tests/server.js';

const LATE_ANSWER_MS = 300;

function Probe() {
  const { user, status, login } = useAuth();
  return (
    <>
      <p>{status}</p>
      <p>{user ? `signed in as ${user.username}` : 'signed out'}</p>
      <button type="button" onClick={() => login('worker', 'worker')}>
        Sign in
      </button>
    </>
  );
}

describe('AuthProvider', () => {
  it('keeps the user signed in when a replaced session check answers late', async () => {
    let checks = 0;
    server.use(
      http.get('*/api/v1/auth/me', async () => {
        checks += 1;
        if (checks === 1) await delay(LATE_ANSWER_MS);
        return HttpResponse.json({ status: 401, message: 'No session' }, { status: 401 });
      }),
    );
    render(
      <StrictMode>
        <AuthProvider>
          <Probe />
        </AuthProvider>
      </StrictMode>,
    );
    await screen.findByText('ready');

    await userEvent.setup().click(screen.getByRole('button', { name: 'Sign in' }));
    await screen.findByText('signed in as worker');
    await act(() => delay(LATE_ANSWER_MS * 2));

    expect(checks).toBe(2);
    expect(screen.getByText('signed in as worker')).toBeInTheDocument();
  });
});
