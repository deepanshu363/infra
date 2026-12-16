import { __wrap } from '../../test/wrapper';
import { Build } from '.';
import { BuildRouteParams } from '../../hooks/useRouteParams';
import { HttpResponse, http } from 'msw';
import { screen, waitFor } from '@testing-library/react';
import { url } from '../../test/url';

const params: BuildRouteParams = {
  build: '2',
  product: 'test_product_1',
  branch: 'master',
  component: 'test_component_1',
  version: '2.0.0',
};

__wrap({ Build }, test => {
  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('Build/HighLevelBuildReport'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading build.'));
        screen.getByText('OOPS');
      }));

  test('should display empty build details', async builder =>
    builder
      .params(params)
      .hash('details')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no stages to display.'));
        screen.getByText('There are no parameters to display.');
      }));

  test('should display empty build promotions', async builder =>
    builder
      .params(params)
      .hash('milestones')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no promotions to display.'));
      }));

  test('should display empty build dependencies', async builder =>
    builder
      .params(params)
      .hash('dependencies')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no dependencies to display.'));
      }));

  test('should display empty build verdir', async builder =>
    builder
      .params(params)
      .hash('verdir')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no verdir results to display.'));
      }));

  test('should display empty build coverity', async builder =>
    builder
      .params(params)
      .hash('coverity')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no coverity scans to display.'));
      }));

  test('should display empty build tests', async builder =>
    builder
      .params(params)
      .hash('tests')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no test results to display.'));
      }));

  test('should display empty build interop', async builder =>
    builder
      .params(params)
      .hash('interop')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no interop results to display.'));
      }));

  test('should display empty build coverage', async builder =>
    builder
      .params(params)
      .hash('coverage')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no coverage scans to display.'));
      }));

  test('should display empty build protex', async builder =>
    builder
      .params(params)
      .hash('protex')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no protex scans to display.'));
      }));

  test('should display empty build logs', async builder =>
    builder
      .params(params)
      .hash('logs')
      .execute(async () => {
        screen.getByText('Loading build');
        await waitFor(() => screen.getByText('There are no logs to display.'));
        screen.getByText('Artifactory URL not available.');
      }));
});
