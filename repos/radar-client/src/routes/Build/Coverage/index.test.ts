import { __wrap } from '../../../test/wrapper';
import { Coverage } from '.';
import { expect } from 'vitest';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { HttpResponse, http } from 'msw';
import { mock_build, mock_empty_build } from '../../../test/mocks/build';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';

__wrap({ Coverage }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('CodeCoverage/CodeCoverageResults'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading coverage.'));
        screen.getByText('OOPS');
      }));

  test('should display no coverage scans', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_empty_build)).execute(async () => {
      await waitFor(() => screen.getByText('There are no coverage scans to display.'));
    }));

  test('should display coverage details', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('test coverage tool name test coverage tool version'));
      expect(screen.getByRole('link', { name: 'Open' })).toHaveAttribute(
        'href',
        'http://coverage.example.com/',
      );
    }));
});
