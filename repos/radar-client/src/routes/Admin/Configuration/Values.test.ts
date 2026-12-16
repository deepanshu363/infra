import { __wrap, helper } from '../../../test/wrapper';
import { ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API } from '../../../redux/epics/configuration/addBuildConfigurationValueToGroupEpic';
import { CREATE_BUILD_CONFIGURATION_VALUE_API } from '../../../redux/epics/configuration/createBuildConfigurationValueEpic';
import { DELETE_BUILD_CONFIGURATION_VALUE_API } from '../../../redux/epics/configuration/deleteBuildConfigurationValueEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Values } from './Values';
import { HttpResponse, http } from 'msw';
import { UPDATE_BUILD_CONFIGURATION_VALUE_API } from '../../../redux/epics/configuration/updateBuildConfigurationValueEpic';
import { url } from '../../../test/url';
import { REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_API } from '../../../redux/epics/configuration/removeBuildConfigurationValueGroupEpics';

__wrap({ Values }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText(
        "You don't have permission to create, update or delete configuration values.",
      );
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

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
        await waitFor(() =>
          screen.getByText('An error occurred while loading configuration values.'),
        );
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('buildconfiguration/getvalues'), () => HttpResponse.json([]))),
      )
      .permission(CREATE_BUILD_CONFIGURATION_VALUE_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no configuration values to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of values', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should create value', async builder =>
    builder.permission(CREATE_BUILD_CONFIGURATION_VALUE_API).execute(async () => {
      await waitFor(() => screen.getByText('New'));
      fireEvent.click(screen.getByText('New'));
      expect(screen.getByRole('heading').textContent).toBe('Create configuration value');
      fireEvent.change(screen.getByRole('textbox', { name: 'Key' }), {
        target: { value: 'created test key 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Value' }), {
        target: { value: 'created test value 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'created test description 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected value has been created successfully.'));
      helper.tableSnapshot();
    }));

  test('should update value', async builder =>
    builder.permission(UPDATE_BUILD_CONFIGURATION_VALUE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('cell')[1]);
      expect(screen.getByRole('heading').textContent).toBe('Edit configuration value');
      fireEvent.change(screen.getByRole('textbox', { name: 'Key' }), {
        target: { value: 'updated test key 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Value' }), {
        target: { value: 'created test value 1' },
      });
      fireEvent.change(screen.getByRole('textbox', { name: 'Description' }), {
        target: { value: 'updated test description 1' },
      });
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected value has been updated successfully.'));
      helper.tableSnapshot();
    }));

  test('should delete value', async builder =>
    builder.permission(DELETE_BUILD_CONFIGURATION_VALUE_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Delete build configuration value');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected value has been deleted successfully.'));
      buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
    }));

  test('should remove value from group', async builder =>
    builder.permission(REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'remove group' });
      expect(buttons.length).toBe(3);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe(
        'Remove build configuration group from value',
      );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected value has been updated successfully.'));
      buttons = screen.getAllByRole('button', { name: 'remove group' });
      expect(buttons.length).toBe(2);
    }));

  test('should remove value from group via modal', async builder =>
    builder.permission(ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'edit groups' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe(
        'Edit build configuration groups for value',
      );
      let item = screen.getByRole('listitem', { name: 'mock group a' });
      expect(item).toHaveClass('text-primary');
      fireEvent.click(item);
      await waitFor(() => screen.getByText('The selected value has been updated successfully.'));
      item = screen.getByRole('listitem', { name: 'mock group a' });
      expect(item).toHaveClass('text-body');
    }));

  test('should add value to group via modal', async builder =>
    builder.permission(ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'edit groups' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe(
        'Edit build configuration groups for value',
      );
      let item = screen.getByRole('listitem', { name: 'mock group b' });
      expect(item).toHaveClass('text-body');
      fireEvent.click(item);
      await waitFor(() => screen.getByText('The selected value has been updated successfully.'));
      item = screen.getByRole('listitem', { name: 'mock group b' });
      expect(item).toHaveClass('text-primary');
    }));
});
