import { describe, expect, it, vi } from 'vitest';
import { createRoot } from 'react-dom/client';

vi.mock('./routes/App', () => ({ App: vi.fn() }));
vi.mock('react-dom/client', () => ({
  createRoot: vi.fn().mockImplementation(() => ({
    render: vi.fn(),
  })),
}));

describe('index', () => {
  it('should render', async () => {
    const root = document.createElement('div');
    root.setAttribute('id', 'root');
    document.body.append(root);
    await import('.');
    expect(createRoot).toHaveBeenCalledWith(root);
  });
});
