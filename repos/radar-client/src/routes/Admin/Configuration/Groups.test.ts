import { __wrap, helper } from '../../../test/wrapper';
import { CREATE_BUILD_CONFIGURATION_GROUP_API } from '../../../redux/epics/configuration/createBuildConfigurationGroupEpic';
import { DELETE_BUILD_CONFIGURATION_GROUP_API } from '../../../redux/epics/configuration/deleteBuildConfigurationGroupEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Groups } from './Groups';
import { HttpResponse, http } from 'msw';
import { UPDATE_BUILD_CONFIGURATION_GROUP_API } from '../../../redux/epics/configuration/updateBuildConfigurationGroupEpic';
import { url } from '../../../test/url';

__wrap({ Groups }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText(
        "You don't have permission to create, update or delete configuration groups.",
      );
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(
          http.get(url('buildconfiguration/getgroups'), () =>
            HttpResponse.json('OOPS', { status: 500 }),
          ),
        ),
      )
      .execute(async () => {
        await waitFor(() =>
          screen.getByText('An error occurred while loading configuration groups.'),
        );
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('buildconfiguration/getgroups'), () => HttpResponse.json([]))),
      )
      .permission(CREATE_BUILD_CONFIGURATION_GROUP_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no configuration groups to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of groups', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should create group', async builder =>
    builder.permission(CREATE_BUILD_CONFIGURATION_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByText('New'));
      fireEvent.click(screen.getByText('New'));
      expect(screen.getByRole('heading').textContent).toBe('Create configuration group');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'created test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'created test description 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected group has been created successfully.'));
      helper.tableSnapshot();
    }));

  test('should update group', async builder =>
    builder.permission(UPDATE_BUILD_CONFIGURATION_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[1]);
      expect(screen.getByRole('heading').textContent).toBe('Edit configuration group');
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'updated test name 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'updated test description 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected group has been updated successfully.'));
      helper.tableSnapshot();
    }));

  test('should delete group', async builder =>
    builder.permission(DELETE_BUILD_CONFIGURATION_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Delete build configuration group');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected group has been deleted successfully.'));
      buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
    }));
});
