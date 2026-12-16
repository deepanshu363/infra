import { __wrap, helper } from '../../../test/wrapper';
import { expect } from 'vitest';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { Milestones } from '.';
import { mock_build, mock_empty_build } from '../../../test/mocks/build';
import { UPDATE_MILESTONE_API } from '../../../redux/epics/build/updateMilestoneEpic';
import { url } from '../../../test/url';
import userEvent from '@testing-library/user-event';

__wrap({ Milestones }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('Build/BuildMilestoneHistory'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading promotions.'));
        screen.getByText('OOPS');
      }));

  test('should display no promotions scans', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_empty_build)).execute(async () => {
      await waitFor(() => screen.getByText('There are no promotions to display.'));
    }));

  test('should display empty milestones details', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(http.get(url('Build/BuildMilestoneHistory'), () => HttpResponse.json([]))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no promotions to display.'));
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
      }));

  test('should display milestones details', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
      screen.getByRole('heading', { name: 'Update milestone' });
      screen.getByText("You don't have permission to update build.");
    }));

  test('should display milestone actions', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      screen.getByRole('heading', { name: 'Update milestone' });
      const rows = screen.getAllByRole('row').slice(1);
      expect(rows.length).toBe(4);
      // promotion 1
      fireEvent.click(within(rows[0]).getAllByRole('cell')[0]);
      screen.getByRole('heading', { name: 'Build milestone actions' });
      helper.tableSnapshot(screen.getByRole('dialog'));
      fireEvent.click(screen.getByRole('button', { name: 'Close' }));
      // promotion 2
      fireEvent.click(within(rows[1]).getAllByRole('cell')[0]);
      screen.getByRole('heading', { name: 'Build milestone actions' });
      helper.tableSnapshot(screen.getByRole('dialog'));
      fireEvent.click(screen.getByRole('button', { name: 'Close' }));
      // promotion 3
      fireEvent.click(within(rows[2]).getAllByRole('cell')[0]);
      screen.getByRole('heading', { name: 'Build milestone actions' });
      helper.tableSnapshot(screen.getByRole('dialog'));
      fireEvent.click(screen.getByRole('button', { name: 'Close' }));
      // promotion 4
      fireEvent.click(within(rows[3]).getAllByRole('cell')[0]);
      screen.getByRole('heading', { name: 'Build milestone actions' });
      screen.getByText('There are no actions to display.');
      fireEvent.click(screen.getByRole('button', { name: 'Close' }));
    }));

  test('should update milestone', async builder =>
    builder
      .permission(UPDATE_MILESTONE_API)
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        screen.getByRole('heading', { name: 'Update milestone' });

        fireEvent.change(screen.getByRole('textbox', { name: 'Comment' }), {
          target: { value: 'test milestone comment' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'New milestone' }),
          screen.getByRole('option', { name: 'test milestone 1' }),
        );
        expect(screen.queryByText('GitHub')).not.toBeInTheDocument();
        expect(screen.queryByText('Custom tag')).not.toBeInTheDocument();
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'New milestone' }),
          screen.getByRole('option', { name: 'test milestone 2' }),
        );
        screen.getByText('The following actions will be executed after the selected promotion:');
        screen.getByText('test milestone action name 1');
        screen.getByText('tag github');
        expect(screen.queryByText('Custom tag')).not.toBeInTheDocument();
        fireEvent.click(screen.getByRole('radio', { name: 'Yes' }));
        screen.getByText('Custom tag');
        fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
        await waitFor(() => screen.getByText('The selected build has been updated successfully.'));
      }));
});
