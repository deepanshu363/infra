import { __wrap } from '../../test/wrapper';
import { Components } from './Components';
import { CREATE_COMPONENT_API } from '../../redux/epics/launchpad/createComponentEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { Launchpad } from '.';
import { UPDATE_COMPONENT_API } from '../../redux/epics/launchpad/updateComponentEpic';
import { url } from '../../test/url';
import userEvent from '@testing-library/user-event';

const LaunchpadComponents = () => (
  <Launchpad>
    <Components />
  </Launchpad>
);

__wrap({ LaunchpadComponents }, test => {
  test('should display error', async builder =>
    builder
      .location('/Launchpad/Components')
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

  test('should display components form', async builder =>
    builder.location('/Launchpad/Components').execute(async () => {
      screen.getByText('Loading products');
      await waitFor(() => screen.getByText('Manage components'));
    }));

  test('should create component', async builder =>
    builder
      .location('/Launchpad/Products')
      .permission(CREATE_COMPONENT_API)
      .execute(async () => {
        screen.getByText('Loading products');
        await waitFor(() => screen.getByText('Manage components'));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Product' }),
          screen.getByRole('option', { name: 'test product 1' }),
        );
        var option = screen.getByRole('option', { name: 'New component' }) as HTMLOptionElement;
        expect(option.selected).toBe(true);
        fireEvent.change(screen.getByRole('textbox', { name: 'Short name' }), {
          target: { value: 'created_test_short_name_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Long name' }), {
          target: { value: 'created test long name 1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Whitelist at' }),
          screen.getByRole('option', { name: 'test milestone 1' }),
        );
        await waitFor(() =>
          screen.getByRole('button', { name: /Manage whitelisting exclusions/i }),
        );
        fireEvent.click(screen.getByRole('button', { name: /Manage whitelisting exclusions/i }));
        fireEvent.change(screen.getByPlaceholderText('Enter glob...'), {
          target: { value: 'test_.zip' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'Close' }));
        fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('Loading products'));
        await waitFor(() =>
          screen.getByText('The selected component has been created successfully.'),
        );
      }));

  test('should update component', async builder =>
    builder
      .location('/Launchpad/Components')
      .permission(UPDATE_COMPONENT_API)
      .execute(async () => {
        screen.getByText('Loading products');
        await waitFor(() => screen.getByText('Manage components'));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Product' }),
          screen.getByRole('option', { name: 'test product 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 1' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Short name' }), {
          target: { value: 'updated_test_short_name_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Long name' }), {
          target: { value: 'updated test long name 1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Whitelist at' }),
          screen.getByRole('option', { name: 'test milestone 1' }),
        );
        await waitFor(() =>
          screen.getByRole('button', { name: /Manage whitelisting exclusions/i }),
        );
        fireEvent.click(screen.getByRole('button', { name: /Manage whitelisting exclusions/i }));
        fireEvent.click(screen.getByRole('button', { name: 'Add entry' }));
        fireEvent.change(screen.getByPlaceholderText('Enter glob...'), {
          target: { value: 'test_.zip' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'Close' }));
        fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('Loading products'));
        await waitFor(() =>
          screen.getByText('The selected component has been updated successfully.'),
        );
      }));
});
