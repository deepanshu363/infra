import { __wrap, helper } from '../../../test/wrapper';
import { CREATE_JOB_API } from '../../../redux/epics/jobs/createJobEpic';
import { DELETE_JOB_API } from '../../../redux/epics/jobs/deleteJobEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { Jobs } from '.';
import { UPDATE_JOB_API } from '../../../redux/epics/jobs/updateJobEpic';
import { url } from '../../../test/url';
import userEvent from '@testing-library/user-event';

__wrap({ Jobs }, test => {
  test('should display error', async builder =>
    builder
      .product(1)
      .network(server =>
        server.use(
          http.get(url('product/getAllProducts'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        screen.getByText('Loading products');
        await waitFor(() => screen.getByText('An error occurred while loading products.'));
        screen.getByText('OOPS');
      }));

  test('should display no permission message', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() =>
        screen.getByText(
          "You don't have permission to create, update or delete jobs for this product.",
        ),
      );
    }));

  test('should display list of jobs', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should not display jobs', async builder =>
    builder.product(3).execute(async () => {
      await waitFor(() => screen.getByText('There are no jobs to display.'));
    }));

  test('should display error', async builder =>
    builder.product(4).execute(async () => {
      await waitFor(() => screen.getByText('An error occurred while loading jobs.'));
    }));

  test('should create git pipeline job', async builder =>
    builder
      .product(1)
      .permission(CREATE_JOB_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getByRole('button', { name: 'New' }));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 1' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Job name' }), {
          target: { value: 'created test job name1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Git' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository owner' }), {
          target: { value: 'created test repo owner 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository name' }), {
          target: { value: 'created test repo name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Pipeline' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Jenkinsfile path' }), {
          target: { value: 'created test jenkinsfile path name 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Includes' }), {
          target: { value: 'created test includes 1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('The selected job has been created successfully.'));
      }));

  test('should create git multi-branch job', async builder =>
    builder
      .product(1)
      .permission(CREATE_JOB_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getByRole('button', { name: 'New' }));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 1' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Job name' }), {
          target: { value: 'created test job name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Git' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository owner' }), {
          target: { value: 'created test repo owner 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository name' }), {
          target: { value: 'created test repo name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Multi-branch' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Jenkinsfile path' }), {
          target: { value: 'created test jenkinsfile path name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Branches' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Includes' }), {
          target: { value: 'created test includes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Excludes' }), {
          target: { value: 'created test excludes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Suppress trigger for branch' }), {
          target: { value: 'created test suppress trigger 1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('The selected job has been created successfully.'));
      }));

  test('should create github job', async builder =>
    builder
      .product(1)
      .permission(CREATE_JOB_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getByRole('button', { name: 'New' }));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 1' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Job name' }), {
          target: { value: 'created test job name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'GitHub' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository owner' }), {
          target: { value: 'created test repo owner 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository name' }), {
          target: { value: 'created test repo name 1' },
        });
        expect(screen.queryByText('Fork discovery trust level')).not.toBeInTheDocument();
        fireEvent.click(screen.getByRole('checkbox', { name: 'Fork head' }));
        screen.getByText('Fork discovery trust level');
        fireEvent.click(screen.getByRole('radio', { name: 'Contributors' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Jenkinsfile path' }), {
          target: { value: 'created test jenkinsfile path name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Branches' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Includes' }), {
          target: { value: 'created test includes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Excludes' }), {
          target: { value: 'created test excludes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Suppress trigger for branch' }), {
          target: { value: 'created test suppress trigger 1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('The selected job has been created successfully.'));
      }));

  test('should update git pipeline job', async builder =>
    builder
      .product(1)
      .permission(UPDATE_JOB_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getByRole('cell', { name: 'test job 1' }));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 2' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Job name' }), {
          target: { value: 'updated test job name1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Git' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository owner' }), {
          target: { value: 'updated test repo owner 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository name' }), {
          target: { value: 'updated test repo name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Pipeline' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Jenkinsfile path' }), {
          target: { value: 'updated test jenkinsfile path name 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Includes' }), {
          target: { value: 'updated test includes 1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('The selected job has been updated successfully.'));
      }));

  test('should update git multi-branch job', async builder =>
    builder
      .product(1)
      .permission(UPDATE_JOB_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getByRole('cell', { name: 'test job 1' }));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 2' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Job name' }), {
          target: { value: 'updated test job name1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Git' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository owner' }), {
          target: { value: 'updated test repo owner 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository name' }), {
          target: { value: 'updated test repo name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Multi-branch' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Jenkinsfile path' }), {
          target: { value: 'updated test jenkinsfile path name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Branches' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Includes' }), {
          target: { value: 'updated test includes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Excludes' }), {
          target: { value: 'updated test excludes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Suppress trigger for branch' }), {
          target: { value: 'updated test suppress trigger 1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('The selected job has been updated successfully.'));
      }));

  test('should update github job', async builder =>
    builder
      .product(1)
      .permission(UPDATE_JOB_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getByRole('cell', { name: 'test job 1' }));
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Component' }),
          screen.getByRole('option', { name: 'test component 2' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Job name' }), {
          target: { value: 'created test job name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'GitHub' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository owner' }), {
          target: { value: 'created test repo owner 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Repository name' }), {
          target: { value: 'created test repo name 1' },
        });
        expect(screen.queryByText('Fork discovery trust level')).not.toBeInTheDocument();
        fireEvent.click(screen.getByRole('checkbox', { name: 'Fork head' }));
        screen.getByText('Fork discovery trust level');
        fireEvent.click(screen.getByRole('radio', { name: 'Contributors' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Jenkinsfile path' }), {
          target: { value: 'created test jenkinsfile path name 1' },
        });
        fireEvent.click(screen.getByRole('radio', { name: 'Branches' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Includes' }), {
          target: { value: 'created test includes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Excludes' }), {
          target: { value: 'created test excludes 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Suppress trigger for branch' }), {
          target: { value: 'created test suppress trigger 1' },
        });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        screen.getByRole('status');
        await waitFor(() => screen.getByText('The selected job has been updated successfully.'));
      }));

  test('should copy remote auth token', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('cell', { name: 'test job 1' }));
      const token = screen.getByRole('textbox', { name: 'Remote token' }) as HTMLInputElement;
      expect(token.value).toBe('test remote auth token');
      fireEvent.click(screen.getByRole('button', { name: 'copy' }));
      await waitFor(() => screen.getByText('Copied to clipboard!'));
    }));

  test('should delete job', async builder =>
    builder
      .product(1)
      .permission(DELETE_JOB_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getAllByRole('button', { name: 'delete' })[0]);
        screen.getByRole('heading', { name: 'Delete job' });
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() => screen.getByText('The selected job has been deleted successfully.'));
        expect(screen.queryByRole('option', { name: 'test job 1' })).not.toBeInTheDocument();
      }));

  test('should display error when fetching parameters', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('button', { name: 'webhook' })[4]);
      screen.getByText('Loading parameters');
      await waitFor(() => screen.getByText('An error occurred while loading parameters.'));
      screen.getByText('OOPS');
    }));

  test('should display error when fetching branches', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('button', { name: 'webhook' })[5]);
      screen.getByText('Loading branches');
      await waitFor(() => screen.getByText('An error occurred while loading branches.'));
      screen.getByText('OOPS');
    }));

  test('should display error when no branches for mb pipeline', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('button', { name: 'webhook' })[2]);
      screen.getByText('Loading branches');
      await waitFor(() => screen.getByText('No branches available.'));
    }));

  test('should copy the webhook link without parameters', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('button', { name: 'webhook' })[0]);
      screen.getByText('Loading parameters');
      await waitFor(() => screen.getByRole('button', { name: 'Copy to clipboard' }));
      screen.getByRole('button', { name: 'No parameters available' });
      const textarea = screen.getByRole('textbox', { name: 'url' }) as HTMLTextAreaElement;
      expect(textarea.value).toBe(url('BuildSystemJob/WebhookJobTrigger?jobId=1'));
      fireEvent.click(screen.getByRole('button', { name: 'Copy to clipboard' }));
      screen.getByText('Copied to clipboard!');
    }));

  test('should copy the webhook link with parameters', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('button', { name: 'webhook' })[1]);
      screen.getByText('Loading parameters');
      await waitFor(() => screen.getByRole('button', { name: 'Copy to clipboard' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add parameter' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add parameter' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add parameter' }));
      screen.getByRole('button', { name: 'No parameters available' });
      screen.getByText('test parameter name 1');
      screen.getByText('test parameter name 2');
      screen.getByText('test parameter name 3');
      const textarea = screen.getByRole('textbox', { name: 'url' }) as HTMLTextAreaElement;
      expect(textarea.value).toBe(
        url(
          'BuildSystemJob/WebhookJobTrigger?jobId=2&test%20parameter%20name%201=&test%20parameter%20name%202=true&test%20parameter%20name%203=test%20choice%201',
        ),
      );
      fireEvent.click(screen.getByRole('button', { name: 'Copy to clipboard' }));
      screen.getByText('Copied to clipboard!');
    }));

  test('should copy the webhook link with updated parameters', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('button', { name: 'webhook' })[1]);
      screen.getByText('Loading parameters');
      await waitFor(() => screen.getByRole('button', { name: 'Copy to clipboard' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add parameter' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add parameter' }));
      fireEvent.click(screen.getByRole('button', { name: 'Add parameter' }));
      screen.getByRole('button', { name: 'No parameters available' });
      screen.getByText('test parameter name 1');
      screen.getByText('test parameter name 2');
      screen.getByText('test parameter name 3');
      let removeButtons = screen.getAllByRole('button', { name: 'remove' });
      expect(removeButtons.length).toBe(3);
      fireEvent.click(removeButtons[0]);
      removeButtons = screen.getAllByRole('button', { name: 'remove' });
      expect(removeButtons.length).toBe(2);
      await userEvent.selectOptions(
        screen.getAllByRole('combobox')[1],
        screen.getAllByRole('option', { name: 'test parameter name 1' })[1],
      );
      const textarea = screen.getByRole('textbox', { name: 'url' }) as HTMLTextAreaElement;
      expect(textarea.value).toBe(
        url(
          'BuildSystemJob/WebhookJobTrigger?jobId=2&test%20parameter%20name%202=true&test%20parameter%20name%201=',
        ),
      );
      fireEvent.click(screen.getByRole('button', { name: 'Copy to clipboard' }));
      screen.getByText('Copied to clipboard!');
    }));
});
