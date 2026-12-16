import { __wrap, helper } from '../../../test/wrapper';
import { CREATE_USER_GROUP_API } from '../../../redux/epics/permissions/createUserGroupEpic';
import { DELETE_USER_GROUP_API } from '../../../redux/epics/permissions/deleteUserGroupEpic';
import { EDIT_USER_GROUP_API } from '../../../redux/epics/permissions/editUserGroupEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { mock_no_permissions } from '../../../test/mocks/permissions';
import { url } from '../../../test/url';
import { UserPermissions } from './UserPermissions';
import userEvent from '@testing-library/user-event';

__wrap({ UserPermissions }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText("You don't have permission to create, update or delete user groups.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('Membership/All'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading user groups.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('Membership/All'), () => HttpResponse.json(mock_no_permissions))),
      )
      .permission(CREATE_USER_GROUP_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no user groups to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of groups', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should display restricted warning', async builder =>
    builder.permission(EDIT_USER_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('cell', { name: 'group 3 restricted' }));
      expect(within(screen.getByRole('dialog')).getByRole('alert').textContent).toBe(
        'Group group 3 is restricted and may not be edited.',
      );
    }));

  test('should create group', async builder =>
    builder.permission(CREATE_USER_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByText('New'));
      fireEvent.click(screen.getByText('New'));
      expect(screen.getByRole('heading').textContent).toBe('Create user permission group');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'created test name 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected group has been created successfully.'));
      helper.tableSnapshot();
    }));

  test('should update group', async builder =>
    builder.permission(EDIT_USER_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('cell', { name: 'group 4' }));
      expect(screen.getByRole('heading').textContent).toBe('Edit user permission group');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'updated test name 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      helper.tableSnapshot();
    }));

  test('should delete group', async builder =>
    builder.permission(DELETE_USER_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Delete user permissions group');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected group has been deleted successfully.'));
      expect(screen.queryByRole('button', { name: 'delete' })).not.toBeInTheDocument();
    }));

  test('should update group users', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByTitle('Users');
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Edit user group users');
      await waitFor(() => screen.getByRole('button', { name: 'Add all' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add all' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      within(screen.getByTestId('available')).getByText('The are no items to display.');
      fireEvent.click(screen.getByRole('button', { name: 'Remove all' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      within(screen.getByTestId('active')).getByText('The are no items to display.');
      fireEvent.change(within(screen.getByTestId('available')).getByRole('textbox'), {
        target: { value: 'two' },
      });
      expect(within(screen.getByTestId('available')).getAllByRole('option').length).toBe(1);
    }));

  test('should update group permissions', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByTitle('Permissions');
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Edit user group permissions');
      await waitFor(() => screen.getByRole('button', { name: 'Add all' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add all' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      within(screen.getByTestId('available')).getByText('The are no items to display.');
      fireEvent.click(screen.getByRole('button', { name: 'Remove all' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      within(screen.getByTestId('active')).getByText('The are no items to display.');
      fireEvent.change(within(screen.getByTestId('available')).getByRole('textbox'), {
        target: { value: 'docker' },
      });
      expect(within(screen.getByTestId('available')).getAllByRole('option').length).toBe(1);
    }));

  test('should add one permission to group', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByTitle('Permissions');
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Edit user group permissions');
      await waitFor(() => screen.getByRole('button', { name: 'Add' }));
      await userEvent.selectOptions(
        within(screen.getByTestId('available')).getByRole('listbox'),
        within(screen.getByTestId('available')).getByRole('option', { name: 'docker/docker' }),
      );
      fireEvent.click(screen.getByRole('button', { name: 'Add' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      expect(within(screen.getByTestId('active')).getAllByRole('option').length).toBe(2);
    }));

  test('should remove one permission from group', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByTitle('Permissions');
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Edit user group permissions');
      await waitFor(() => screen.getByRole('button', { name: 'Remove' }));
      await userEvent.selectOptions(
        within(screen.getByTestId('active')).getByRole('listbox'),
        within(screen.getByTestId('active')).getByRole('option', { name: 'build/build' }),
      );
      fireEvent.click(screen.getByRole('button', { name: 'Remove' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      expect(within(screen.getByTestId('active')).getByText('The are no items to display.'));
    }));

  test('should add one user to group', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByTitle('Users');
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Edit user group users');
      await waitFor(() => screen.getByRole('button', { name: 'Add' }));
      await userEvent.selectOptions(
        within(screen.getByTestId('available')).getByRole('listbox'),
        within(screen.getByTestId('available')).getByRole('option', { name: 'User Three' }),
      );
      fireEvent.click(screen.getByRole('button', { name: 'Add' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      expect(within(screen.getByTestId('available')).getByText('The are no items to display.'));
    }));

  test('should remove one user from group', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByTitle('Users');
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Edit user group users');
      await waitFor(() => screen.getByRole('button', { name: 'Remove' }));
      await userEvent.selectOptions(
        within(screen.getByTestId('active')).getByRole('listbox'),
        within(screen.getByTestId('active')).getByRole('option', { name: 'User One' }),
      );
      fireEvent.click(screen.getByRole('button', { name: 'Remove' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      expect(within(screen.getByTestId('active')).getAllByRole('option').length).toBe(1);
    }));
});
