import { __wrap, helper } from '../../test/wrapper';
import { Builds } from '.';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { mock_builds } from '../../test/mocks/builds';
import { url } from '../../test/url';

__wrap({ Builds }, test => {
  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.post(url('build/GetBuildsForComponent'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading the builds.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(
          http.post(url('build/GetBuildsForComponent'), () =>
            HttpResponse.json({ ...mock_builds, Builds: [], Count: 0 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no builds to display.'));
      }));

  test('should display list of builds', async builder =>
    builder.execute(async () => {
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should display list of builds for version', async builder =>
    builder.params({ version: '1.0.0' }).execute(async () => {
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should trigger build - pipeline no parameters', async builder =>
    builder.params({ version: '1.0.0' }).execute(async () => {
      const test_job = 'test job 1';
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: '▶ Build now' }));
      screen.getByRole('heading', { name: 'Build now' });
      screen.getByText('Loading jobs');
      await waitFor(() => screen.getByText('Please select a job:'));
      const job = screen.getAllByRole('listitem').find(item => item.textContent === test_job);
      expect(job).toBeInTheDocument();
      if (job) {
        fireEvent.click(job);
      }
      screen.getByText('Loading parameters');
      await waitFor(() => screen.getByText('There are no available parameters for your job.'));
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      screen.getByText('Loading');
      await waitFor(() => screen.getByRole('alert'));
      expect(screen.getByRole('alert').textContent).toBe(
        'The selected job has been triggered successfully',
      );
    }));

  test('should trigger build - pipeline with parameters', async builder =>
    builder.params({ version: '1.0.0' }).execute(async () => {
      const test_job = 'test job 2';
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: '▶ Build now' }));
      screen.getByRole('heading', { name: 'Build now' });
      screen.getByText('Loading jobs');
      await waitFor(() => screen.getByText('Please select a job:'));
      const job = screen.getAllByRole('listitem').find(item => item.textContent === test_job);
      expect(job).toBeInTheDocument();
      if (job) {
        fireEvent.click(job);
      }
      screen.getByText('Loading parameters');
      await waitFor(() => screen.getByText('Please provide the parameters:'));
      screen.getByText('test parameter name 1');
      screen.getByText('test parameter name 2');
      screen.getByText('test parameter name 3');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      screen.getByText('Loading');
      await waitFor(() => screen.getByRole('alert'));
      expect(screen.getByRole('alert').textContent).toBe(
        'An error occurred while triggering the selected job.OOPS',
      );
    }));

  test('should trigger build - mb pipeline no branches', async builder =>
    builder.params({ version: '1.0.0' }).execute(async () => {
      const test_job = 'test job 3';
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: '▶ Build now' }));
      screen.getByRole('heading', { name: 'Build now' });
      screen.getByText('Loading jobs');
      await waitFor(() => screen.getByText('Please select a job:'));
      const job = screen.getAllByRole('listitem').find(item => item.textContent === test_job);
      expect(job).toBeInTheDocument();
      if (job) {
        fireEvent.click(job);
      }
      screen.getByText('Loading branches');
      await waitFor(() => screen.getByText('There are no branches to display.'));
    }));

  test('should trigger build - mb pipeline with branches no parameters', async builder =>
    builder.params({ version: '1.0.0' }).execute(async () => {
      const test_job = 'test job 4';
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: '▶ Build now' }));
      screen.getByRole('heading', { name: 'Build now' });
      screen.getByText('Loading jobs');
      await waitFor(() => screen.getByText('Please select a job:'));
      const job = screen.getAllByRole('listitem').find(item => item.textContent === test_job);
      expect(job).toBeInTheDocument();
      if (job) {
        fireEvent.click(job);
      }
      await waitFor(() => screen.getByText('Loading branches'));
      await waitFor(() => screen.getByText('Please select a branch:'));
      const branch = screen.getAllByRole('listitem').find(item => item.textContent === 'master');
      expect(branch).toBeInTheDocument();
      if (branch) {
        fireEvent.click(branch);
      }
      screen.getByText('Loading parameters');
      await waitFor(() => screen.getByText('There are no available parameters for your job.'));
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      screen.getByText('Loading');
      await waitFor(() => screen.getByRole('alert'));
      expect(screen.getByRole('alert').textContent).toBe(
        'An error occurred while triggering the selected job.OOPS',
      );
    }));

  test('should trigger build - pipeline parameters error', async builder =>
    builder.params({ version: '1.0.0' }).execute(async () => {
      const test_job = 'test job 5';
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: '▶ Build now' }));
      screen.getByRole('heading', { name: 'Build now' });
      screen.getByText('Loading jobs');
      await waitFor(() => screen.getByText('Please select a job:'));
      const job = screen.getAllByRole('listitem').find(item => item.textContent === test_job);
      expect(job).toBeInTheDocument();
      if (job) {
        fireEvent.click(job);
      }
      await waitFor(() => screen.getByRole('alert'));
      expect(screen.getByRole('alert').textContent).toBe(
        'An error occurred while loading parameters.OOPS',
      );
    }));

  test('should trigger build - mb pipeline branches error', async builder =>
    builder.params({ version: '1.0.0' }).execute(async () => {
      const test_job = 'test job 6';
      screen.getByText('Loading builds');
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: '▶ Build now' }));
      screen.getByRole('heading', { name: 'Build now' });
      screen.getByText('Loading jobs');
      await waitFor(() => screen.getByText('Please select a job:'));
      const job = screen.getAllByRole('listitem').find(item => item.textContent === test_job);
      expect(job).toBeInTheDocument();
      if (job) {
        fireEvent.click(job);
      }
      await waitFor(() => screen.getByRole('alert'));
      expect(screen.getByRole('alert').textContent).toBe(
        'An error occurred while loading branches.OOPS',
      );
    }));
});
