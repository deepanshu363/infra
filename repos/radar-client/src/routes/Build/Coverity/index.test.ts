import { __wrap, helper } from '../../../test/wrapper';
import { expect } from 'vitest';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { HttpResponse, http } from 'msw';
import { mock_build, mock_coverity, mock_empty_build } from '../../../test/mocks/build';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';
import { Coverity } from '../Coverity';

__wrap({ Coverity }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('Coverity/CoverityResults'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading coverity.'));
        screen.getByText('OOPS');
      }));

  test('should display no coverity scans', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_empty_build)).execute(async () => {
      await waitFor(() => screen.getByText('There are no coverity scans to display.'));
    }));

  test('should display empty coverity details', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('Coverity/CoverityResults'), () =>
            HttpResponse.json([{ ...mock_coverity[0], DefectsList: [] }]),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('test coverity target'));
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
      }));

  test('should display coverity details', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('test coverity target'));
      helper.tableSnapshot();
    }));
});
