import { MockedFunction, describe, expect, it, vi } from 'vitest';
import { ReloadContext } from './ReloadContext';
import { useContext } from 'react';
import { useReloadContext } from './useReloadContext';

vi.mock('react', () => ({ useContext: vi.fn(), createContext: vi.fn() }));

const useContextMock = useContext as MockedFunction<typeof useContext>;

describe('useReloadContext', () => {
  it('should return context', () => {
    useContextMock.mockImplementationOnce(() => 'DUMMY');
    expect(useReloadContext()).toBe('DUMMY');
    expect(useContext).toHaveBeenCalledWith(ReloadContext);
  });
  it('should throw', () => {
    useContextMock.mockImplementationOnce(() => null);
    expect(() => useReloadContext()).toThrow('Could not find a ReloadContext');
    expect(useContext).toHaveBeenCalledWith(ReloadContext);
  });
});
