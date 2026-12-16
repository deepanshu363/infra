import { __wrap } from '../../../test/wrapper';
import { screen, waitFor } from '@testing-library/react';
import { Banner } from './Banner';
import { expect } from 'vitest';
import { FETCH_BANNER_FULFILLED } from '../../../redux/slices/common';

__wrap({ Banner }, test => {
  test('should not display banner', async builder =>
    builder.execute(async () => {
      expect(screen.queryAllByRole('alert').length).toBe(0);
    }));

  test('should display banner', async builder =>
    builder
      .dispatch(
        FETCH_BANNER_FULFILLED({
          RADAR_BANNER: 'test banner message',
          RADAR_BANNER_TYPE: 'danger',
        }),
      )
      .execute(async () => {
        await waitFor(() => screen.getByRole('alert'));
        screen.getByText('test banner message');
        expect(screen.getByRole('alert').classList).toContain('alert-danger');
      }));
});
