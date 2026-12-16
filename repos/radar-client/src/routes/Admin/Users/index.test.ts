import { __wrap, helper } from '../../../test/wrapper';
import { HttpResponse, http } from 'msw';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';
import { Users } from '.';

__wrap({ Users }, test => {
  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('Membership/All'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading users.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('Membership/All'), () => HttpResponse.json({ Users: [] }))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no users to display.'));
      }));

  test('should display list of users', async builder =>
    builder.execute(async () => {
      screen.getByText('Loading users');
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));
});
