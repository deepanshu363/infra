import { __wrap, helper } from '../../../test/wrapper';
import { Configs } from './Configs';
import { CREATE_CONFIG_API } from '../../../redux/epics/signing/createConfigEpic';
import { DELETE_CONFIG_API } from '../../../redux/epics/signing/deleteConfigEpic';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { UPDATE_CONFIG_API } from '../../../redux/epics/signing/updateConfigEpic';
import { url } from '../../../test/url';
import userEvent from '@testing-library/user-event';
import { mock_signing_no_data } from '../../../test/mocks/signing';

__wrap({ Configs }, test => {
  test('should display no permissions message', async builder =>
    builder.execute(async () => {
      screen.getByText("You don't have permission to create, update or delete configurations.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));

  test('should display error', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json('OOPS', { status: 500 }))),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading configurations.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .network(server =>
        server.use(http.get(url('signing/all'), () => HttpResponse.json(mock_signing_no_data))),
      )
      .permission(CREATE_CONFIG_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('There are no configurations to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of configs', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      helper.tableSnapshot();
    }));

  test('should create config', async builder =>
    builder.permission(CREATE_CONFIG_API).execute(async () => {
      await waitFor(() => screen.getByText('New'));
      fireEvent.click(screen.getByText('New'));
      expect(screen.getByRole('heading').textContent).toBe('Create signing config');
      // Valid cert is enabled in the drop-down control
      expect(screen.getByRole('option', { name: 'CertName1' })).not.toBeDisabled();
      // Expired cert is disabled in the drop-down control
      expect(screen.getByRole('option', { name: 'CertName2' })).toBeDisabled();
      fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
        target: { value: 'created test name 1' },
      });
      await userEvent.selectOptions(
        screen.getByRole('combobox', { name: 'Type' }),
        screen.getByRole('option', { name: 'TypeName1' }),
      );
      fireEvent.change(screen.getByRole('textbox', { name: 'Custom cert' }), {
        target: { value: 'created test custom cert 1' },
      });
      await userEvent.selectOptions(
        screen.getByRole('combobox', { name: 'Certificate' }),
        screen.getByRole('option', { name: 'CertName1' }),
      );
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected config has been created successfully.'));
      helper.tableSnapshot();
    }));

  test('should update config', async builder =>
    builder
      .permission(CREATE_CONFIG_API, UPDATE_CONFIG_API, DELETE_CONFIG_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getAllByRole('cell')[1]);
        expect(screen.getByRole('heading').textContent).toBe('Edit signing config');
        fireEvent.change(screen.getByRole('textbox', { name: 'Name' }), {
          target: { value: 'updated test name 1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Type' }),
          screen.getByRole('option', { name: 'TypeName2' }),
        );
        fireEvent.change(screen.getByRole('textbox', { name: 'Custom cert' }), {
          target: { value: 'updated test custom cert 1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Certificate' }),
          screen.getByRole('option', { name: 'CertName2' }),
        );
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() => screen.getByText('The selected config has been updated successfully.'));
        helper.tableSnapshot();
      }));

  test('should delete config', async builder =>
    builder.permission(DELETE_CONFIG_API).execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      let buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(2);
      fireEvent.click(buttons[0]);
      expect(screen.getByRole('heading').textContent).toBe('Delete config');
      fireEvent.click(screen.getByRole('button', { name: 'OK' }));
      await waitFor(() => screen.getByText('The selected config has been deleted successfully.'));
      buttons = screen.getAllByRole('button', { name: 'delete' });
      expect(buttons.length).toBe(1);
    }));

  test('should copy pipeline code', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getAllByRole('button', { name: 'Pipeline code' })[0]);
      expect(screen.getByRole('heading').textContent).toBe('Copy signing pipeline code');
      fireEvent.click(screen.getByRole('button', { name: 'Add file path' }));
      fireEvent.change(screen.getAllByPlaceholderText('Path to the file or files to sign')[1], {
        target: { value: 'test path' },
      });
      const textbox = screen.getByRole('textbox', { name: 'Pipeline code' }) as HTMLTextAreaElement;
      expect(textbox.value).toMatchSnapshot();
      fireEvent.click(screen.getByRole('button', { name: 'Copy to clipboard' }));
      screen.getByText('Copied to clipboard!');
    }));
});
