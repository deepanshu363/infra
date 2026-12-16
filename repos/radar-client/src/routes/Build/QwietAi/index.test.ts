import { __wrap, helper } from '../../../test/wrapper';
import { expect } from 'vitest';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { HttpResponse, http } from 'msw';
import { mock_build, mock_empty_build } from '../../../test/mocks/build';
import { QwietAi } from '.';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';

__wrap({ QwietAi }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('QwietAi/Scans'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading qwiet ai scans.'));
        screen.getByText('OOPS');
      }));

  test('should display no qwiet ai scans', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_empty_build)).execute(async () => {
      await waitFor(() => screen.getByText('There are no qwiet ai scans to display.'));
    }));

  test('should display qwiet ai scan details', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('test app name 1'));
      const links = screen.getAllByRole('link', { name: 'Open scan page' });
      expect(links[0]).toHaveAttribute('href', 'http://shiftleft.example.com/1/');
      expect(links[1]).toHaveAttribute('href', 'http://shiftleft.example.com/2/');
      helper.tableSnapshot();
    }));
});
