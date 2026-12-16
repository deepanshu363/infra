import { describe, expect, vi, it, beforeEach } from 'vitest';
import { theme } from './theme';
import { INIT_DARK_THEME, SET_DARK_THEME } from '../slices/theme';

const mockStore = {
  dispatch: vi.fn(),
  getState: vi.fn(),
};
const next = vi.fn();
const spy = vi.spyOn(document.documentElement, 'setAttribute');

describe('theme middleware', () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });
  it('should init dark', () => {
    theme(mockStore)(next)({ type: 'EMPTY' });
    expect(spy).not.toHaveBeenCalledWith();
  });
  it('should init light', () => {
    mockStore.getState.mockImplementation(() => ({ theme: false }));
    theme(mockStore)(next)(INIT_DARK_THEME());
    expect(spy).toHaveBeenCalledWith('data-bs-theme', 'light');
  });
  it('should init dark', () => {
    mockStore.getState.mockImplementation(() => ({ theme: true }));
    theme(mockStore)(next)(INIT_DARK_THEME());
    expect(spy).toHaveBeenCalledWith('data-bs-theme', 'dark');
  });
  it('should set light', () => {
    theme(mockStore)(next)(SET_DARK_THEME(false));
    expect(spy).toHaveBeenCalledWith('data-bs-theme', 'light');
  });
  it('should set dark', () => {
    theme(mockStore)(next)(SET_DARK_THEME(true));
    expect(spy).toHaveBeenCalledWith('data-bs-theme', 'dark');
  });
});
