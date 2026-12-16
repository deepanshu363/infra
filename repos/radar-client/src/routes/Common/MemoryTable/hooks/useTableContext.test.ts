import { MemoryTableContext } from '../MemoryTableContext';
import { MockedFunction, describe, expect, it, vi } from 'vitest';
import { useContext } from 'react';
import { useTableContext } from './useTableContext';

vi.mock('react', () => ({ useContext: vi.fn(), createContext: vi.fn() }));

const useContextMock = useContext as MockedFunction<typeof useContext>;

describe('useTableContext', () => {
  it('should return context', () => {
    useContextMock.mockImplementationOnce(() => 'DUMMY');
    expect(useTableContext()).toBe('DUMMY');
    expect(useContext).toHaveBeenCalledWith(MemoryTableContext);
  });
  it('should throw', () => {
    useContextMock.mockImplementationOnce(() => null);
    expect(() => useTableContext()).toThrow('Could not find a MemoryTableContext');
    expect(useContext).toHaveBeenCalledWith(MemoryTableContext);
  });
});
