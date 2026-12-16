import { __wrap, helper } from '../../../test/wrapper';
import { EditUsers } from './EditUsers';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { mock_no_permissions } from '../../../test/mocks/permissions';
import { REMOVE_PRODUCT_USER_API } from '../../../redux/epics/permissions/removeProductUserEpic';
import { UPDATE_PRODUCT_USER_API } from '../../../redux/epics/permissions/updateProductUserEpic';
import { url } from '../../../test/url';
import userEvent from '@testing-library/user-event';

__wrap({ EditUsers }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText("You don't have permission to update or remove users.");
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('Membership/All'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading product users.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('Membership/All'), () => HttpResponse.json(mock_no_permissions))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no product users to display.'));
      }));

  test('should display list of groups', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should update user', async builder =>
    builder.permission(UPDATE_PRODUCT_USER_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let option = screen.getByRole('option', { name: 'group 1' }) as HTMLOptionElement;
      expect(option.selected).toBe(true);
      await userEvent.selectOptions(
        screen.getByRole('combobox'),
        screen.getByRole('option', { name: 'group 2' }),
      );
      await waitFor(() => screen.getByText('The selected user has been updated successfully.'));
      option = screen.getByRole('option', { name: 'group 2' }) as HTMLOptionElement;
      expect(option.selected).toBe(true);
    }));

  test('should delete user', async builder =>
    builder.permission(REMOVE_PRODUCT_USER_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
      fireEvent.click(buttons[0]);
      await waitFor(() => screen.getByText('The selected user has been removed successfully.'));
      expect(screen.queryByRole('button', { name: 'delete' })).not.toBeInTheDocument();
    }));
});
