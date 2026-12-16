import { __wrap } from '../../../test/wrapper';
import { Details } from '.';
import { expect } from 'vitest';
import { FETCH_BUILD_FULFILLED } from '../../../redux/slices/build';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { HttpResponse, http } from 'msw';
import { mock_build } from '../../../test/mocks/build';
import { RETAIN_PERMANENTLY_API } from '../../../redux/epics/build/retainEpic';
import { url } from '../../../test/url';
import { RESCHEDULE_AV_SCAN_API } from '../../../redux/epics/build/rescheduleAvScanEpic';

__wrap({ Details }, test => {
  test('should display error', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .network(server =>
        server.use(
          http.get(url('Build/BuildRecord'), () => HttpResponse.json('OOPS', { status: 500 })),
        ),
      )
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading details.'));
        screen.getByText('OOPS');
      }));

  test('should display permission warning', async builder =>
    builder.dispatch(FETCH_BUILD_FULFILLED(mock_build)).execute(async () => {
      await waitFor(() => screen.getByText('Artifacts'));
      expect(screen.getByTestId('Retained permanently').textContent).toBe('Retained permanentlyNo');
      expect(screen.getByTestId('Can be retained').textContent).toBe('Can be retainedYes');
      expect(screen.queryByRole('button', { name: 'Retain permanently' })).not.toBeInTheDocument();
      screen.getByText("You don't have permission to retain this build.");
      screen.getByText("You don't have permission to re-schedule the av scan for this build.");
    }));

  test('should retain build', async builder =>
    builder
      .permission(RETAIN_PERMANENTLY_API)
      .dispatch(FETCH_BUILD_FULFILLED({ ...mock_build, BuildRecordID: 2 }))
      .execute(async () => {
        await waitFor(() => screen.getByText('Artifacts'));
        expect(screen.getByTestId('Retained permanently').textContent).toBe(
          'Retained permanentlyNo',
        );
        expect(screen.getByTestId('Can be retained').textContent).toBe('Can be retainedYes');
        fireEvent.click(screen.getByRole('button', { name: 'Retain permanently' }));
        await waitFor(() =>
          screen.getByText('The selected artifact retention has been updated successfully.'),
        );
        expect(screen.getByTestId('Retained permanently').textContent).toBe(
          'Retained permanentlyYes',
        );
        expect(screen.getByTestId('Can be retained').textContent).toBe('Can be retainedN/A');
      }));

  test('should not retain build', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED(mock_build))
      .permission(RETAIN_PERMANENTLY_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('Artifacts'));
        await waitFor(() => screen.getByRole('button', { name: 'Retain permanently' }));
        fireEvent.click(screen.getByRole('button', { name: 'Retain permanently' }));
        await waitFor(() =>
          screen.getByText('An error occurred while updating the selected artifact retention.'),
        );
      }));

  test('should not be able to re-schedule av scan', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED({ ...mock_build, BuildRecordID: 2 }))
      .permission(RESCHEDULE_AV_SCAN_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('Av scan details'));
        await waitFor(() => screen.getByRole('button', { name: 'Re-schedule scan' }));
        const button = screen.getByRole('button', {
          name: 'Re-schedule scan',
        }) as HTMLButtonElement;
        expect(button.disabled).toBeTruthy();
      }));

  test('should not re-schedule av scan', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED({ ...mock_build, BuildRecordID: 1 }))
      .permission(RESCHEDULE_AV_SCAN_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('Av scan details'));
        await waitFor(() => screen.getByRole('button', { name: 'Re-schedule scan' }));
        fireEvent.click(screen.getByRole('button', { name: 'Re-schedule scan' }));
        await waitFor(() =>
          screen.getByText(
            'An error occurred while re-scheduling the av scan for the selected build.',
          ),
        );
      }));

  test('should re-schedule av scan', async builder =>
    builder
      .dispatch(FETCH_BUILD_FULFILLED({ ...mock_build, BuildRecordID: 3 }))
      .permission(RESCHEDULE_AV_SCAN_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('Av scan details'));
        await waitFor(() => screen.getByRole('button', { name: 'Re-schedule scan' }));
        fireEvent.click(screen.getByRole('button', { name: 'Re-schedule scan' }));
        await waitFor(() =>
          screen.getByText('The av scan has been re-scheduled for the selected build.'),
        );
      }));
});
