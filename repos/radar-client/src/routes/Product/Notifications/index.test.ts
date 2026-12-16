import { __wrap, helper } from '../../../test/wrapper';
import { HttpResponse, http } from 'msw';
import { Notifications } from '.';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { UPDATE_NOTIFICATION_API } from '../../../redux/epics/notifications/updateNotificationEpic';
import { url } from '../../../test/url';

__wrap({ Notifications }, test => {
  test('should display notifications', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
      screen.getByText("You don't have permission to update notifications.");
    }));

  test('should display error', async builder =>
    builder.product(2).execute(async () => {
      await waitFor(() => screen.getByText('An error occurred while loading notifications.'));
      screen.getByText('OOPS');
    }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('notification/subscriptions'), () => HttpResponse.json([]))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no notifications to display.'));
      }));

  test('should update notification', async builder =>
    builder.permission(UPDATE_NOTIFICATION_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[2]);
      await waitFor(() => screen.getByText('Test notification description 2'));
      fireEvent.change(screen.getByRole('textbox', { name: 'Emails' }), {
        target: { value: 'test.updated.user@trellix.com' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('The selected notification has been updated successfully.'),
      );
      screen.getByText('test.updated.user@trellix.com');
    }));

  test('should fail to update notification', async builder =>
    builder.permission(UPDATE_NOTIFICATION_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[0]);
      await waitFor(() => screen.getByText('Test notification description 1'));
      fireEvent.change(screen.getByRole('textbox', { name: 'Emails' }), {
        target: { value: 'test.updated.user@trellix.com' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() =>
        screen.getByText('An error occurred while updating the selected notification.'),
      );
    }));
});
