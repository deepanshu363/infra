import { __wrap, helper } from '../../../test/wrapper';
import { Dependencies } from '.';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mock_build } from '../../../test/mocks/build';

__wrap({ Dependencies }, test => {
  test('should display upstream dependencies', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('View dependencies documentation'));
      helper.tableSnapshot();
    }));

  test('should display downstream dependencies', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('View dependencies documentation'));
      fireEvent.click(screen.getByText('Downstream'));
      helper.tableSnapshot();
    }));

  test('should display artifactory dependencies', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('View dependencies documentation'));
      fireEvent.click(screen.getByText('Artifactory'));
      helper.tableSnapshot();
    }));

  test('should display ecm dependencies', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('View dependencies documentation'));
      fireEvent.click(screen.getByText('Ecm'));
      helper.tableSnapshot();
    }));

  test('should display git checkouts', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('View dependencies documentation'));
      fireEvent.click(screen.getByText('Git'));
      helper.tableSnapshot();
      fireEvent.click(screen.getByText('1 scans'));
      screen.getByText('Qwiet ai scans');
      helper.tableSnapshot(screen.getByRole('dialog'));
    }));
});
