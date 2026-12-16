import { __wrap, helper } from '../../../test/wrapper';
import { Certs } from './Certs';
import { CREATE_CERTIFICATE_API } from '../../../redux/epics/signing/createCertificateEpic';
import { DELETE_CERTIFICATE_API } from '../../../redux/epics/signing/deleteCertificateEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';
import { HttpResponse, http } from 'msw';
import { mock_signing_no_data } from '../../../test/mocks/signing';
import { UPDATE_CERTIFICATE_API } from '../../../redux/epics/signing/updateCertificateEpic';

__wrap({ Certs }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText("You don't have permission to create, update or delete certificates.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json('OOPS', { status: 500 }))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading certificates.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json(mock_signing_no_data))),
      )
      .permission(CREATE_CERTIFICATE_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no certificates to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of certs', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      // Expired cert is highlighted in red
      expect(screen.getByText('2000-01-01')).toHaveClass('text-danger');
      // Valid cert is not highlighted
      expect(screen.getByText('3000-01-01')).not.toHaveClass('text-danger');
      helper.tableSnapshot();
    }));

  test('should create certificate', async builder =>
    builder.permission(CREATE_CERTIFICATE_API).execute(async () => {
      await waitFor(() => screen.getByText('New'));
      fireEvent.click(screen.getByText('New'));
      expect(screen.getByRole('heading').textContent).toBe('Create signing certificate');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'created test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'created test description 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Hash' }), {
        target: { value: 'created test hash 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Expiration date' }), {
        target: { value: 'created test expiration date 1' },
      });
      fireEvent.click(screen.getByRole('radio', { name: 'Yes' }));
      fireEvent.change(screen.getByRole('textbox', { name: 'Public cert' }), {
        target: { value: 'created test public cert 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Key container' }), {
        target: { value: 'created test key container 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description url' }), {
        target: { value: 'created test description url 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('The selected certificate has been created successfully.'),
      );
      helper.tableSnapshot();
    }));

  test('should update certificate', async builder =>
    builder.permission(UPDATE_CERTIFICATE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[1]);
      expect(screen.getByRole('heading').textContent).toBe('Edit signing certificate');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'updated test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'updated test description 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Hash' }), {
        target: { value: 'updated test hash 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Expiration date' }), {
        target: { value: 'updated test expiration date 1' },
      });
      fireEvent.click(screen.getByRole('radio', { name: 'Yes' }));
      fireEvent.change(screen.getByRole('textbox', { name: 'Public cert' }), {
        target: { value: 'updated test public cert 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Key container' }), {
        target: { value: 'updated test key container 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description url' }), {
        target: { value: 'updated test description url 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('The selected certificate has been updated successfully.'),
      );
      helper.tableSnapshot();
    }));

  test('should delete certificate', async builder =>
    builder.permission(DELETE_CERTIFICATE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Delete certificate');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('The selected certificate has been deleted successfully.'),
      );
      buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
    }));
});
