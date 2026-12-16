import { __wrap, helper } from '../../../test/wrapper';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { HttpResponse, http } from 'msw';
import { mock_build, mock_empty_build } from '../../../test/mocks/build';
import { screen, waitFor } from '@testing-library/react';
import { Interop } from '.';
import { url } from '../../../test/url';
import userEvent from '@testing-library/user-event';

__wrap({ Interop }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('InterOp/InterOpTestResults'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading interop.'));
        screen.getByText('OOPS');
      }));

  test('should display no interop results', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_empty_build)).execute(async () => {
      await waitFor(() => screen.getByText('There are no interop results to display.'));
    }));

  test('should display interop details', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getAllByRole('table'));
      helper.tableSnapshot(screen.getByTestId('test-summary'));
      helper.tableSnapshot(screen.getByTestId('test-records'));
    }));

  test('should change records', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getAllByRole('table'));
      await userEvent.selectOptions(
        screen.getByRole('combobox'),
        screen.getByRole('option', { name: '2. test type 2' }),
      );
      screen.getByText('There are no interop records to display.');
    }));
});
