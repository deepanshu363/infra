import { __wrap } from '../../test/wrapper';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { Launchpad } from '.';
import { Products } from './Products';
import { UPDATE_PRODUCT_API } from '../../redux/epics/launchpad/updateProductEpic';
import { url } from '../../test/url';
import userEvent from '@testing-library/user-event';

const LaunchpadProducts = () => (
  <Launchpad>
    <Products />
  </Launchpad>
);

__wrap({ LaunchpadProducts }, test => {
  test('should display error', async builder =>
    builder
      .location('/Launchpad/Products')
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

  test('should display products form', async builder =>
    builder.location('/Launchpad/Products').execute(async () => {
      screen.getByText('Loading products');
      await waitFor(() => screen.getByText('Manage products'));
    }));

  test('should create product', async builder =>
    builder.location('/Launchpad/Products').execute(async () => {
      screen.getByText('Loading products');
      await waitFor(() => screen.getByText('Manage products'));
      var option = screen.getByRole('option', { name: 'New product' }) as HTMLOptionElement;
      expect(option.selected).toBe(true);
      fireEvent.change(screen.getByRole('textbox', { name: 'Short name' }), {
        target: { value: 'created test short name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Long name' }), {
        target: { value: 'created test long name 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
      screen.getByRole('status');
      await waitFor(() => screen.getByText('Loading products'));
      await waitFor(() => screen.getByText('The selected product has been created successfully.'));
    }));

  test('should update product', async builder =>
    builder
      .location('/Launchpad/Products')
      .permission(UPDATE_PRODUCT_API)
      .execute(async () => {
        screen.getByText('Loading products');
        await waitFor(() => screen.getByText('Manage products'));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Product' }),
          screen.getByRole('option', { name: 'test product 1' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Short name' }), {
          target: { value: 'updated test short name 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Long name' }), {
          target: { value: 'updated test long name 1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('Loading products'));
        await waitFor(() =>
          screen.getByText('The selected product has been updated successfully.'),
        );
      }));
});
