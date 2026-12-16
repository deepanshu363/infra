import { __wrap, helper } from '../../../test/wrapper';
import { HttpResponse, http } from 'msw';
import { Links } from '.';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../../test/url';

__wrap({ Links }, test => {
  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('buildconfiguration/getvalues'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading links.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('buildconfiguration/getvalues'), () => HttpResponse.json([]))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no links to display.'));
      }));

  test('should display list of values', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('buildconfiguration/getvalues'), () =>
            HttpResponse.json([
              {
                Description: 'test description 1',
                Groups: ['ADMIN_LINKS'],
                Value: 'http://example.com/1',
              },
              {
                Description: 'test description 2',
                Groups: ['WILL_DISPLAY', 'ADMIN_LINKS'],
                Value: 'http://example.com/2',
              },
              {
                Description: 'test description 3',
                Groups: ['WILL_NOT_DISPLAY'],
                Value: 'http://example.com/3',
              },
            ]),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        helper.tableSnapshot();
      }));
});
