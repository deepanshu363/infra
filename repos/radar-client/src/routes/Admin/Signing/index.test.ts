import { __wrap } from '../../../test/wrapper';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Signing } from '.';

__wrap({ Signing }, test => {
  test('should display configs', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByText('Types'));
      fireEvent.click(screen.getByText('Configs'));
      screen.getByText("You don't have permission to create, update or delete configurations.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
  test('should display types', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByText('Types'));
      screen.getByText("You don't have permission to create, update or delete types.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
  test('should display certs', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByText('Certs'));
      screen.getByText("You don't have permission to create, update or delete certificates.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
  test('should display types', async builder =>
    builder.execute(async () => {
      await waitFor(() => screen.getByRole('table'));
      fireEvent.click(screen.getByText('Services'));
      screen.getByText("You don't have permission to create, update or delete services.");
      expect(screen.queryByText('New')).not.toBeInTheDocument();
    }));
});
