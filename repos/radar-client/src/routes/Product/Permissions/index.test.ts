import { __wrap } from '../../../test/wrapper';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { ProductPermissions } from '.';

__wrap({ ProductPermissions }, test => {
  test('should display values', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: 'Add' }));
      fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
      screen.getByText("You don't have permission to update or remove users.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
  test('should display types', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: 'Add' }));
      screen.getByText("You don't have permission to add users.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
});
