import { __wrap, helper } from '../../../test/wrapper';
import { DESTROY_SERVERS_API } from '../../../redux/epics/servers/destroyServersEpic';
import { EXECUTE_SCRIPT_API } from '../../../redux/epics/scripts/executeScriptEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { PROVISION_SERVERS_API } from '../../../redux/epics/servers/provisionServersEpic';
import { REBOOT_SERVERS_API } from '../../../redux/epics/servers/rebootServersEpic';
import { RECONFIGURE_SERVERS_API } from '../../../redux/epics/servers/reconfigureServersEpic';
import { Servers } from '.';
import { url } from '../../../test/url';

__wrap({ Servers }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText(
        "You don't have permission to provision, reboot, reconfigure, execute scripts on or destroy servers.",
      );
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('product/servers'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading servers.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server => server.use(http.get(url('product/servers'), () => HttpResponse.json([]))))
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no servers to display.'));
      }));

  test('should display list of servers', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should display server logs and reload', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('link', { name: 'Ready' }));
      expect(screen.getByRole('heading').textContent).toBe('Server logs');
      screen.getByText('Loading server');
      await waitFor(() => screen.getByText('test server log message 1'));
      helper.tableSnapshot(screen.getByRole('dialog'));
      // reload the table
      fireEvent.click(screen.getByRole('button', { name: 'Reload' }));
      screen.getByRole('status');
      await waitFor(() => screen.getByText('test server log message 1'));
    }));

  test('should display empty server logs', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('link', { name: 'Error' }));
      expect(screen.getByRole('heading').textContent).toBe('Server logs');
      screen.getByText('Loading server');
      await waitFor(() => screen.getByText('There are no logs to display.'));
    }));

  test('should destroy servers', async builder =>
    builder.permission(DESTROY_SERVERS_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('checkbox')[0]);
      expect(screen.getByTestId('current-selection').textContent).toBe('2/2 selected');
      fireEvent.click(screen.getByRole('button', { name: 'Destroy' }));
      expect(screen.getByRole('heading').textContent).toBe('Destroy servers');
      expect(screen.getByRole('dialog').textContent).toBe(
        'You are about to destroy the current instances for:test product 1test product 2You cannot undo this.',
      );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('The selected servers have been scheduled for destruction successfully.'),
      );
    }));

  test('should reboot servers', async builder =>
    builder.permission(REBOOT_SERVERS_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('checkbox')[0]);
      fireEvent.click(screen.getByRole('button', { name: 'Reboot' }));
      expect(screen.getByRole('heading').textContent).toBe('Reboot servers');
      expect(screen.getByRole('dialog').textContent).toBe(
        'You are about to reboot the current instances for:test product 1test product 2You cannot undo this.',
      );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('The selected servers have been scheduled for reboot successfully.'),
      );
    }));

  test('should reconfigure servers', async builder =>
    builder.permission(RECONFIGURE_SERVERS_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('checkbox')[0]);
      fireEvent.click(screen.getByRole('button', { name: 'Reconfigure' }));
      expect(screen.getByRole('heading').textContent).toBe('Reconfigure servers');
      expect(screen.getByRole('dialog').textContent).toBe(
        'You are about to reconfigure the current instances for:test product 1test product 2You cannot undo this.',
      );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText(
          'The selected servers have been scheduled for reconfiguration successfully.',
        ),
      );
    }));

  test('should provision one server', async builder =>
    builder.permission(PROVISION_SERVERS_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('checkbox')[1]);
      fireEvent.click(screen.getByRole('button', { name: 'Provision' }));
      expect(screen.getByRole('heading').textContent).toBe('Provision server');
      screen.getByText('Loading templates');
      await waitFor(() => screen.getByText('You cannot undo this.'));
      // FIXME: selecting template breaks form submission
      // await userEvent.selectOptions(
      //   screen.getByRole('combobox', { name: 'Template name' }),
      //   screen.getByRole('option', { name: 'test template 1' }),
      // );
      // await userEvent.selectOptions(
      //   screen.getByRole('combobox', { name: 'Template version' }),
      //   screen.getByRole('option', { name: '2.0.0' }),
      // );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('The selected servers have been scheduled for provisioning successfully.'),
      );
    }));

  test('should execute script without parameters', async builder =>
    builder.permission(EXECUTE_SCRIPT_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('checkbox')[0]);
      fireEvent.click(screen.getByRole('button', { name: 'Scripts' }));
      expect(screen.getByRole('heading').textContent).toBe('Server scripts');
      screen.getByText('Loading scripts');
      await waitFor(() => screen.getByRole('list'));
      const item = screen
        .getAllByRole('listitem')
        .find(item => item.textContent === 'test script 1');
      expect(item).toBeInTheDocument();
      if (item) {
        fireEvent.click(item);
      }
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The script has been executed'));
      expect(
        [...screen.getByTestId('script-execution-results').children].map(l => l.textContent),
      ).toMatchSnapshot();
    }));

  test('should execute script with parameters and error', async builder =>
    builder
      .permission(EXECUTE_SCRIPT_API)
      .network(server =>
        server.use(
          http.post(url('server/bulkrunscript'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getAllByRole('checkbox')[0]);
        fireEvent.click(screen.getByRole('button', { name: 'Scripts' }));
        expect(screen.getByRole('heading').textContent).toBe('Server scripts');
        screen.getByText('Loading scripts');
        await waitFor(() => screen.getByRole('list'));
        const item = screen
          .getAllByRole('listitem')
          .find(item => item.textContent === 'test script 2');
        expect(item).toBeInTheDocument();
        if (item) {
          fireEvent.click(item);
        }
        fireEvent.change(screen.getByRole('textbox', { name: 'Test Parameter 1' }), {
          target: { value: 'parameter value 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Test Parameter 2' }), {
          target: { value: 'parameter value 2' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('An error occurred while executing the selected script.'),
        );
      }));
});
