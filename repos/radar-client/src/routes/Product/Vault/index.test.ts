import { __wrap, helper } from '../../../test/wrapper';
import { CREATE_CREDENTIAL_API } from '../../../redux/epics/vault/createCredentialEpic';
import { DELETE_CREDENTIAL_API } from '../../../redux/epics/vault/deleteCredentialEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { UPDATE_CREDENTIAL_API } from '../../../redux/epics/vault/updateCredentialEpic';
import { Vault } from '.';
import userEvent from '@testing-library/user-event';

__wrap({ Vault }, test => {
  test('should display no permissions message', async builder =>
    builder.product(1).execute(async () => {
      screen.getByText("You don't have permission to create, update or delete credentials.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

  test('should display error', async builder =>
    builder.product(0).execute(async () => {
      await waitFor(() => screen.getByText('An error occurred while loading credentials.'));
      screen.getByText('OOPS');
    }));

  test('should not display anything', async builder =>
    builder
      .product(1)
      .permission(CREATE_CREDENTIAL_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no credentials to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display credential with warning and set filter', async builder =>
    builder
      .product(2)
      .permission(CREATE_CREDENTIAL_API, UPDATE_CREDENTIAL_API, DELETE_CREDENTIAL_API)
      .execute(async () => {
        screen.getByText('Loading credentials');
        await waitFor(() => screen.getByRole('table'));
        screen.getByText('There is 1 mandatory credential that is not available!');
        screen.getByPlaceholderText('Search 3 credentials…');
        helper.tableSnapshot();
        expect(screen.getAllByRole('row').length).toBe(4);
        fireEvent.click(screen.getByRole('alert'));
        expect(screen.getAllByRole('row').length).toBe(2);
        expect(screen.getByRole('textbox')).toHaveValue('optional:no available:no');
      }));

  test('should display credentials with warning', async builder =>
    builder.product(3).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      screen.getByText('There are 2 mandatory credentials that are not available!');
    }));

  test('should display access info for credential', async builder =>
    builder.product(2).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[0]);
      expect(screen.getByRole('heading').textContent).toBe('Edit credential');
      const alert = within(screen.getByRole('dialog')).getByRole('alert');
      expect(alert.children[1]).toMatchSnapshot();
    }));

  test('should create credential', async builder =>
    builder
      .product(1)
      .permission(CREATE_CREDENTIAL_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('New'));
        fireEvent.click(screen.getByText('New'));
        expect(screen.getByRole('heading').textContent).toBe('Create credential');
        await userEvent.selectOptions(
          screen.getByRole('combobox'),
          screen.getByRole('option', { name: 'Username password' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Id' }), {
          target: { value: 'test_created_id_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
          target: { value: 'test_created_description_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Username' }), {
          target: { value: 'test_created_username_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Secret' }), {
          target: { value: 'test_created_secret_1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected credential has been created successfully.'),
        );
      }));

  test('should create credential of type "string"', async builder =>
    builder
      .product(1)
      .permission(CREATE_CREDENTIAL_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('New'));
        fireEvent.click(screen.getByText('New'));
        expect(screen.getByRole('heading').textContent).toBe('Create credential');
        await userEvent.selectOptions(
          screen.getByRole('combobox'),
          screen.getByRole('option', { name: 'String' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Id' }), {
          target: { value: 'test_created_id_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
          target: { value: 'test_created_description_1' },
        });
        expect(screen.queryByRole('textbox', { name: 'Username' })).not.toBeInTheDocument();
        fireEvent.change(screen.getByRole('textbox', { name: 'Secret' }), {
          target: { value: 'test_created_secret_1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected credential has been created successfully.'),
        );
      }));

  test('should update credential', async builder =>
    builder
      .product(2)
      .permission(UPDATE_CREDENTIAL_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getAllByRole('cell')[1]);
        expect(screen.getByRole('heading').textContent).toBe('Edit credential');
        expect(screen.getByRole('combobox')).toHaveValue('usernamePassword');
        fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
          target: { value: 'test_updated_description_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Username' }), {
          target: { value: 'test_updated_username_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Secret' }), {
          target: { value: 'test_updated_secret_1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected credential has been updated successfully.'),
        );
      }));

  test('should delete credential', async builder =>
    builder
      .product(2)
      .permission(DELETE_CREDENTIAL_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        expect(screen.getAllByRole('row').length).toBe(4);
        const buttons = screen.getAllByRole('button', { name: 'delete' });
        expect(buttons.length).toBe(2);
        fireEvent.click(buttons[1]);
        expect(screen.getByRole('heading').textContent).toBe('Delete credential');
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected credential has been deleted successfully.'),
        );
        expect(screen.getAllByRole('row').length).toBe(3);
      }));
});
