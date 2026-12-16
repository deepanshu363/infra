import { __wrap, helper } from '../../../test/wrapper';
import { CREATE_TYPE_API } from '../../../redux/epics/signing/createTypeEpic';
import { DELETE_TYPE_API } from '../../../redux/epics/signing/deleteTypeEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Types } from './Types';
import { UPDATE_TYPE_API } from '../../../redux/epics/signing/updateTypeEpic';
import userEvent from '@testing-library/user-event';
import { HttpResponse, http } from 'msw';
import { url } from '../../../test/url';
import { mock_signing_no_data } from '../../../test/mocks/signing';

__wrap({ Types }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText("You don't have permission to create, update or delete types.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json('OOPS', { status: 500 }))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading types.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json(mock_signing_no_data))),
      )
      .permission(CREATE_TYPE_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no types to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of types', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should create type', async builder =>
    builder.permission(CREATE_TYPE_API).execute(async () => {
      await waitFor(() => screen.getByText('New'));
      fireEvent.click(screen.getByText('New'));
      expect(screen.getByRole('heading').textContent).toBe('Create signing type');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'created test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'created test description 1' },
      });
      await userEvent.selectOptions(
        screen.getByRole('combobox', { name: 'Hosted on' }),
        screen.getByRole('option', { name: 'osx' }),
      );
      await userEvent.selectOptions(
        screen.getByRole('combobox', { name: 'Service' }),
        screen.getByRole('option', { name: 'ServiceName2' }),
      );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected type has been created successfully.'));
      helper.tableSnapshot();
    }));

  test('should update type', async builder =>
    builder.permission(UPDATE_TYPE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[1]);
      expect(screen.getByRole('heading').textContent).toBe('Edit signing type');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'updated test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'updated test description 1' },
      });
      await userEvent.selectOptions(
        screen.getByRole('combobox', { name: 'Hosted on' }),
        screen.getByRole('option', { name: 'osx' }),
      );
      await userEvent.selectOptions(
        screen.getByRole('combobox', { name: 'Service' }),
        screen.getByRole('option', { name: 'ServiceName2' }),
      );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected type has been updated successfully.'));
      helper.tableSnapshot();
    }));

  test('should delete type', async builder =>
    builder.permission(DELETE_TYPE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Delete type');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected type has been deleted successfully.'));
      buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
    }));
});
