import { __wrap } from '../../../test/wrapper';
import { expect } from 'vitest';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { HttpResponse, http } from 'msw';
import { mock_build, mock_empty_build } from '../../../test/mocks/build';
import { Protex } from '.';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';

__wrap({ Protex }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('Protex/ProtexResults'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading protex.'));
        screen.getByText('OOPS');
      }));

  test('should display no protex scans', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_empty_build)).execute(async () => {
      await waitFor(() => screen.getByText('There are no protex scans to display.'));
    }));

  test('should display protex details', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('test protex project'));
      expect(screen.getByRole('link', { name: 'Open' })).toHaveAttribute(
        'href',
        'http://protex.example.com/',
      );
    }));
});
