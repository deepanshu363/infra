import { __wrap, helper } from '../../../test/wrapper';
import { ADD_PRODUCT_USERS_API } from '../../../redux/epics/permissions/addProductUsersEpic';
import { AddUsers } from './AddUsers';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { mock_no_permissions } from '../../../test/mocks/permissions';
import { url } from '../../../test/url';

__wrap({ AddUsers }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText("You don't have permission to add users.");
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('Membership/All'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading available users.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('Membership/All'), () => HttpResponse.json(mock_no_permissions))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no available users to display.'));
      }));

  test('should display list of users', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should add user', async builder =>
    builder.permission(ADD_PRODUCT_USERS_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'add' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      await waitFor(() => screen.getByText('The selected user has been added successfully.'));
      buttons = screen.getAllByRole('button', { name: 'add' });
      expect(buttons.length).toBe(1);
    }));
});
