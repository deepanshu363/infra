import { __wrap, helper } from '../../../test/wrapper';
import { DESTROY_SERVER_API } from '../../../redux/epics/servers/destroyServerEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { PROVISION_SERVER_API } from '../../../redux/epics/servers/provisionServerEpic';
import { REBOOT_SERVER_API } from '../../../redux/epics/servers/rebootServerEpic';
import { RECONFIGURE_SERVER_API } from '../../../redux/epics/servers/reconfigureServerEpic';
import { Server } from '.';
import { url } from '../../../test/url';

__wrap({ Server }, test => {
  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('product/server'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading server.'));
        screen.getByText('OOPS');
      }));

  test('should display server no permission', async builder =>
    builder.product(1).execute(async () => {
      screen.getByText('Loading server');
      await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
      screen.getByRole('heading', { name: 'Provisioning' });
      screen.getByRole('heading', { name: 'Server Actions' });
      screen.getByRole('link', { name: 'http://jenkins.example.com/1/' });
      screen.getByText('Ready');
      screen.getByText("You don't have permission to provision the server for this product.");
      screen.getByText("You don't have permission to reconfigure this server.");
      screen.getByText("You don't have permission to reboot this server.");
      screen.getByText("You don't have permission to destroy this server.");
    }));

  test('should display no server no permission', async builder =>
    builder.product(3).execute(async () => {
      screen.getByText('Loading server');
      await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
      screen.getByRole('heading', { name: 'Provisioning' });
      expect(screen.queryByRole('heading', { name: 'Server Actions' })).not.toBeInTheDocument();
      screen.getByText("The product's dedicated server is unavailable.");
      screen.getByText("You don't have permission to provision the server for this product.");
      screen.getByText('Click here to open a support ticket');
    }));

  test('should display no server have permission', async builder =>
    builder
      .product(3)
      .permission(PROVISION_SERVER_API)
      .execute(async () => {
        screen.getByText('Loading server');
        await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
        screen.getByRole('heading', { name: 'Provisioning' });
        expect(screen.queryByRole('heading', { name: 'Server Actions' })).not.toBeInTheDocument();
        screen.getByText("The product's dedicated server is unavailable.");
        expect(
          screen.queryByText("You don't have permission to provision the server for this product."),
        ).not.toBeInTheDocument();
        expect(screen.queryByText('Click here to open a support ticket')).not.toBeInTheDocument();
      }));

  test('should display server logs and reload', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
      fireEvent.click(screen.getByRole('button', { name: 'View logs' }));
      screen.getByRole('heading', { name: 'Server logs' });
      await waitFor(() => screen.getByText('test server log message 1'));
      helper.tableSnapshot(screen.getByRole('dialog'));
      // reload the table
      fireEvent.click(screen.getByRole('button', { name: 'Reload' }));
      within(screen.getByRole('button', { name: '. . .' })).getByRole('status');
      await waitFor(() => screen.getByText('test server log message 1'));
    }));

  test('should display empty server logs', async builder =>
    builder.product(2).execute(async () => {
      await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
      fireEvent.click(screen.getByRole('button', { name: 'View logs' }));
      screen.getByRole('heading', { name: 'Server logs' });
      await waitFor(() => screen.getByText('There are no logs to display.'));
    }));

  test('should destroy servers', async builder =>
    builder
      .product(1)
      .permission(DESTROY_SERVER_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
        fireEvent.click(screen.getByRole('button', { name: 'Destroy' }));
        screen.getByRole('heading', { name: 'Destroy server' });
        expect(screen.getByRole('dialog').textContent).toBe(
          'You are about to destroy the selected server.This action cannot be undone!',
        );
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected server has been scheduled for destruction successfully.'),
        );
      }));

  test('should reboot server', async builder =>
    builder
      .product(1)
      .permission(REBOOT_SERVER_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
        fireEvent.click(screen.getByRole('button', { name: 'Reboot' }));
        screen.getByRole('heading', { name: 'Reboot server' });
        expect(screen.getByRole('dialog').textContent).toBe(
          'You are about to perform a cold reboot on the selected server.This action cannot be undone!',
        );
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected server has been scheduled for reboot successfully.'),
        );
      }));

  test('should reconfigure server', async builder =>
    builder
      .product(1)
      .permission(RECONFIGURE_SERVER_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('heading', { name: 'Server Info' }));
        fireEvent.click(screen.getByRole('button', { name: 'Reconfigure' }));
        await waitFor(() =>
          screen.getByText(
            'The selected server has been scheduled for reconfiguration successfully.',
          ),
        );
      }));
});
