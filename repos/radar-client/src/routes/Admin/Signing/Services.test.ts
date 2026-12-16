import { __wrap, helper } from '../../../test/wrapper';
import { CREATE_SERVICE_API } from '../../../redux/epics/signing/createServiceEpic';
import { DELETE_SERVICE_API } from '../../../redux/epics/signing/deleteServiceEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { mock_signing_no_data } from '../../../test/mocks/signing';
import { Services } from './Services';
import { UPDATE_SERVICE_API } from '../../../redux/epics/signing/updateServiceEpic';
import { url } from '../../../test/url';

__wrap({ Services }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText("You don't have permission to create, update or delete services.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json('OOPS', { status: 500 }))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading services.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json(mock_signing_no_data))),
      )
      .permission(CREATE_SERVICE_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no services to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of services', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should create service', async builder =>
    builder.permission(CREATE_SERVICE_API).execute(async () => {
      await waitFor(() => screen.getByText('New'));
      fireEvent.click(screen.getByText('New'));
      expect(screen.getByRole('heading').textContent).toBe('Create signing service');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'created test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'created test description 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Url' }), {
        target: { value: 'created test url 1' },
      });
      fireEvent.click(screen.getByRole('radio', { name: 'No' }));
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected service has been created successfully.'));
      helper.tableSnapshot();
    }));

  test('should update service', async builder =>
    builder.permission(UPDATE_SERVICE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[1]);
      expect(screen.getByRole('heading').textContent).toBe('Edit signing service');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'updated test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'updated test description 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Url' }), {
        target: { value: 'updated test url 1' },
      });
      fireEvent.click(screen.getByRole('radio', { name: 'Yes' }));
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected service has been updated successfully.'));
      helper.tableSnapshot();
    }));

  test('should delete service', async builder =>
    builder.permission(DELETE_SERVICE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Delete service');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected service has been deleted successfully.'));
      buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
    }));
});
