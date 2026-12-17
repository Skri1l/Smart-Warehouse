import '@testing-library/jest-dom/vitest';
import { afterAll, afterEach, beforeAll, vi } from 'vitest';
import { cleanup, configure } from '@testing-library/react';
import { server } from './server.js';
import { resetDb } from '../src/mocks/db.js';

// findBy*/waitFor give up after 1 s by default: too short for a flow of several mocked
// requests on a loaded CI runner (saving a plan posts to Planning, then reloads the list).
configure({ asyncUtilTimeout: 5000 });

// jsdom has no canvas: render charts as a plain placeholder in tests.
vi.mock('react-chartjs-2', () => ({
  Bar: (props) => <div role="img" aria-label={props['aria-label']} />,
}));

if (!window.matchMedia) {
  window.matchMedia = (query) => ({
    matches: false,
    media: query,
    addEventListener() {},
    removeEventListener() {},
  });
}

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => {
  cleanup();
  server.resetHandlers();
  resetDb();
  document.cookie = 'sw_session=; Max-Age=0; path=/';
});
afterAll(() => server.close());
