import { __wrap, helper } from '../../../test/wrapper';
import { CREATE_TRIGGER_API } from '../../../redux/epics/triggers/createTriggerEpic';
import { DELETE_TRIGGER_API } from '../../../redux/epics/triggers/deleteTriggerEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { Triggers } from '.';
import { UPDATE_TRIGGER_API } from '../../../redux/epics/triggers/updateTriggerEpic';
import userEvent from '@testing-library/user-event';

__wrap({ Triggers }, test => {
  test('should not display anything', async builder =>
    builder.product(1).execute(async () => {
      await waitFor(() => screen.getByText('There are no triggers to display.'));
    }));

  test('should display error', async builder =>
    builder.product(2).execute(async () => {
      await waitFor(() => screen.getByText('An error occurred while loading triggers.'));
      screen.getByText('OOPS');
    }));

  test('should display list of triggers', async builder =>
    builder.product(3).execute(async () => {
      screen.getByText('Loading triggers');
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot(undefined, 2);
    }));

  test('should create trigger', async builder =>
    builder
      .product(3)
      .permission(CREATE_TRIGGER_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getByRole('button', { name: 'New' }));
        expect(screen.getByRole('heading').textContent).toBe('Create trigger');
        await waitFor(() => screen.getByRole('textbox', { name: 'Name' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
          target: { value: 'created test trigger 1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source product' }),
          screen.getByRole('option', { name: 'test product 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source component' }),
          screen.getByRole('option', { name: 'test component 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source version' }),
          screen.getByRole('option', { name: '1.0.0' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source milestone' }),
          screen.getByRole('option', { name: 'test milestone 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Target component' }),
          screen.getByRole('option', { name: 'test component 3' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Target job' }),
          screen.getByRole('option', { name: 'test job 1' }),
        );
        screen.getByText('There are no parameters to display.');
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected trigger has been created successfully.'),
        );
      }));

  test('should update trigger', async builder =>
    builder
      .product(3)
      .permission(UPDATE_TRIGGER_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(within(screen.getAllByRole('row')[2]).getAllByRole('cell')[0]);
        expect(screen.getByRole('heading').textContent).toBe('Edit trigger');
        await waitFor(() => screen.getByRole('textbox', { name: 'Name' }));
        fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
          target: { value: 'updated test trigger 1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source product' }),
          screen.getByRole('option', { name: 'test product 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source component' }),
          screen.getByRole('option', { name: 'test component 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source version' }),
          screen.getByRole('option', { name: '1.0.0' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Source milestone' }),
          screen.getByRole('option', { name: 'test milestone 1' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Target component' }),
          screen.getByRole('option', { name: 'test component 3' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Target job' }),
          screen.getByRole('option', { name: 'test job 4' }),
        );
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Target branch' }),
          screen.getByRole('option', { name: 'master' }),
        );
        screen.getByText('There are no parameters to display.');
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected trigger has been updated successfully.'),
        );
      }));

  test('should update trigger with parameters', async builder =>
    builder
      .product(3)
      .permission(UPDATE_TRIGGER_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(within(screen.getAllByRole('row')[3]).getAllByRole('cell')[0]);
        expect(screen.getByRole('heading').textContent).toBe('Edit trigger');
        await waitFor(() => screen.getByRole('textbox', { name: 'Name' }));
        screen.getByText('test parameter name 1');
        expect(
          screen.getAllByText(
            'This parameter is currently part of the trigger definition, but it does not exists in the build system job. Removing it would prevent it from being added back.',
          ).length,
        ).toBe(3);
        fireEvent.click(screen.getAllByRole('button', { name: 'remove' })[0]);
        fireEvent.click(screen.getAllByRole('button', { name: 'remove' })[0]);
        fireEvent.click(screen.getAllByRole('button', { name: 'remove' })[0]);
        screen.getByText('There are no parameters to display.');
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected trigger has been updated successfully.'),
        );
      }));

  test('should delete trigger', async builder =>
    builder
      .product(3)
      .permission(DELETE_TRIGGER_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        let buttons = screen.getAllByRole('button', { name: 'delete' });
        expect(buttons.length).toBe(2);
        fireEvent.click(buttons[0]);
        expect(screen.getByRole('heading').textContent).toBe('Delete trigger');
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected trigger has been deleted successfully.'),
        );
        buttons = screen.getAllByRole('button', { name: 'delete' });
        expect(buttons.length).toBe(1);
      }));
});
