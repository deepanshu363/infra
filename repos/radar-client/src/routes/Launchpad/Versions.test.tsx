import { __wrap } from '../../test/wrapper';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { Launchpad } from '.';
import { UPDATE_VERSION_API } from '../../redux/epics/launchpad/updateVersionEpic';
import { url } from '../../test/url';
import { Versions } from './Versions';
import userEvent from '@testing-library/user-event';

const LaunchpadVersions = () => (
  <Launchpad>
    <Versions />
  </Launchpad>
);

__wrap({ LaunchpadVersions }, test => {
  test('should display error', async builder =>
    builder
      .location('/Launchpad/Versions')
      .network(server =>
        server.use(
          http.get(url('product/getAllProducts'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        screen.getByText('Loading products');
        await waitFor(() => screen.getByText('An error occurred while loading products.'));
        screen.getByText('OOPS');
      }));

  test('should display Versions form', async builder =>
    builder.location('/Launchpad/Versions').execute(async () => {
      screen.getByText('Loading products');
      await waitFor(() => screen.getByText('Manage versions'));
    }));

  test('should update version', async builder =>
    builder
      .location('/Launchpad/Versions')
      .permission(UPDATE_VERSION_API)
      .execute(async () => {
        screen.getByText('Loading products');
        await waitFor(() => screen.getByText('Manage versions'));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Product' }),
          screen.getByRole('option', { name: 'test product 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Version' }),
          screen.getByRole('option', { name: '1.0.0' }),
        );
        fireEvent.change(screen.getByRole('spinbutton', { name: 'Next build number' }), {
          target: { value: '100' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('Loading products'));
        await waitFor(() =>
          screen.getByText('The selected version has been updated successfully.'),
        );
      }));
});
