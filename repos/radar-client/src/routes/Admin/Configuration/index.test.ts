import { __wrap } from '../../../test/wrapper';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Configuration } from '.';

__wrap({ Configuration }, test => {
  test('should display values', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: 'Groups' }));
      fireEvent.click(screen.getByRole('button', { name: 'Values' }));
      screen.getByText(
        "You don't have permission to create, update or delete configuration values.",
      );
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
  test('should display types', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: 'Groups' }));
      screen.getByText(
        "You don't have permission to create, update or delete configuration groups.",
      );
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
});
