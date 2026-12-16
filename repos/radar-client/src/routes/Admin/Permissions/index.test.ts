import { __wrap } from '../../../test/wrapper';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Permissions } from '.';

__wrap({ Permissions }, test => {
  test('should display values', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: 'Product groups' }));
      fireEvent.click(screen.getByRole('button', { name: 'User groups' }));
      screen.getByText("You don't have permission to create, update or delete user groups.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
  test('should display types', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByRole('button', { name: 'Product groups' }));
      screen.getByText("You don't have permission to create, update or delete product groups.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
});
