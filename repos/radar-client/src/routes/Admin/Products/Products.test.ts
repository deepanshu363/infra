import userEvent from '@testing-library/user-event';
import { __wrap, helper } from '../../../test/wrapper';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { ProductAdmin } from './Products';
import { UPDATE_CAN_KEEP_API } from '../../../redux/epics/products/updateCanKeepEpic';
import { UPDATE_VM_SIZE_API } from '../../../redux/epics/products/updateVmSizeEpic';
import { UPDATE_ACTIVE_FLAG_API } from '../../../redux/epics/products/updateActiveFlagEpic';
import { url } from '../../../test/url';

__wrap({ ProductAdmin }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText(
        "You don't have permission to update keep node flag, update max vm size or update product active flag product setting.",
      );
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('product/getAllProducts'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading products.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('product/getAllProducts'), () => HttpResponse.json([]))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no products to display.'));
      }));

  test('should display list of products', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should update can keep flag', async builder =>
    builder.permission(UPDATE_CAN_KEEP_API, UPDATE_VM_SIZE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let dropDown = screen.getAllByRole('combobox', { name: 'Can keep node' })[0];
      expect(dropDown.className).toContain('text-danger');
      await userEvent.selectOptions(
        dropDown,
        within(dropDown).getByRole('option', { name: 'Yes' }),
      );
      await waitFor(() => screen.getByText('The selected product has been updated successfully.'));
      dropDown = screen.getAllByRole('combobox', { name: 'Can keep node' })[0];
      expect(dropDown.className).toContain('text-success');
    }));

  test('should not update can keep flag', async builder =>
    builder
      .network(server =>
        server.use(
          http.post(url('product/updatecankeepnodeonfailure'), () =>
            HttpResponse.json('OOPS', { status: 404 }),
          ),
        ),
      )
      .permission(UPDATE_CAN_KEEP_API, UPDATE_VM_SIZE_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        let dropDown = screen.getAllByRole('combobox', { name: 'Can keep node' })[0];
        expect(dropDown.className).toContain('text-danger');
        await userEvent.selectOptions(
          dropDown,
          within(dropDown).getByRole('option', { name: 'Yes' }),
        );
        await waitFor(() =>
          screen.getByText('An error occurred while updating the selected product.'),
        );
        dropDown = screen.getAllByRole('combobox', { name: 'Can keep node' })[0];
        expect(dropDown.className).toContain('text-danger');
        screen.getByText('OOPS');
      }));

  test('should update max vm size', async builder =>
    builder.permission(UPDATE_CAN_KEEP_API, UPDATE_VM_SIZE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let dropDown = screen.getAllByRole('combobox', { name: 'Max VM size' })[0];
      expect(dropDown.className).toContain('text-success');
      await userEvent.selectOptions(
        dropDown,
        within(dropDown).getByRole('option', { name: 'Medium' }),
      );
      await waitFor(() => screen.getByText('The selected product has been updated successfully.'));
      dropDown = screen.getAllByRole('combobox', { name: 'Max VM size' })[0];
      expect(dropDown.className).toContain('text-warning');
    }));

  test('should not update max vm size', async builder =>
    builder
      .network(server =>
        server.use(
          http.post(url('product/updatemaxvmsize'), () =>
            HttpResponse.json('OOPS', { status: 404 }),
          ),
        ),
      )
      .permission(UPDATE_CAN_KEEP_API, UPDATE_VM_SIZE_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        let dropDown = screen.getAllByRole('combobox', { name: 'Max VM size' })[0];
        expect(dropDown.className).toContain('text-success');
        await userEvent.selectOptions(
          dropDown,
          within(dropDown).getByRole('option', { name: 'Medium' }),
        );
        await waitFor(() =>
          screen.getByText('An error occurred while updating the selected product.'),
        );
        dropDown = screen.getAllByRole('combobox', { name: 'Max VM size' })[0];
        expect(dropDown.className).toContain('text-success');
        screen.getByText('OOPS');
      }));

  test('should show the max vm size chart', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByText('Statistics'));
      expect(screen.queryAllByRole('dialog').length).toBe(1);
      expect(screen.getByRole('heading').textContent).toBe('Product VM size limits');
      fireEvent.click(screen.getByRole('button', { name: 'Close' }));
      expect(screen.queryAllByRole('dialog').length).toBe(0);
    }));

  test('should update active flag', async builder =>
    builder.permission(UPDATE_ACTIVE_FLAG_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let dropDown = screen.getAllByRole('combobox', { name: 'Active Flag' })[0];
      expect(dropDown.className).toContain('text-success');
      await userEvent.selectOptions(dropDown, within(dropDown).getByRole('option', { name: 'No' }));
      await waitFor(() => screen.getByText('The selected product has been updated successfully.'));
      dropDown = screen.getAllByRole('combobox', { name: 'Active Flag' })[0];
      expect(dropDown.className).toContain('text-danger');
    }));

  test('should not update active flag', async builder =>
    builder
      .network(server =>
        server.use(
          http.post(url('product/updateactiveflag'), () =>
            HttpResponse.json('OOPS', { status: 404 }),
          ),
        ),
      )
      .permission(UPDATE_ACTIVE_FLAG_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        let dropDown = screen.getAllByRole('combobox', { name: 'Active Flag' })[0];
        expect(dropDown.className).toContain('text-success');
        await userEvent.selectOptions(
          dropDown,
          within(dropDown).getByRole('option', { name: 'No' }),
        );
        await waitFor(() =>
          screen.getByText('An error occurred while updating the selected product.'),
        );
        dropDown = screen.getAllByRole('combobox', { name: 'Active Flag' })[0];
        expect(dropDown.className).toContain('text-success');
        screen.getByText('OOPS');
      }));
});
