import { __wrap } from '../../../test/wrapper';
import { Logs } from '../Logs';
import { expect } from 'vitest';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { HttpResponse, http } from 'msw';
import { mock_build, mock_empty_build } from '../../../test/mocks/build';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';

__wrap({ Logs }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('Build/ConsoleLog'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading the console log.'));
        screen.getByText('OOPS');
      }));

  test('should display no logs scans', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_empty_build)).execute(async () => {
      await waitFor(() => screen.getByText('There are no logs to display.'));
    }));

  test('should display logs filter', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByRole('textbox'));
      expect(screen.getByRole('textbox').getAttribute('placeholder')).toBe('Search console log…');
    }));
});
