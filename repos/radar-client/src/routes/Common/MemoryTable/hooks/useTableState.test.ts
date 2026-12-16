import { MockedFunction, describe, expect, it, vi } from 'vitest';
import { mockTable } from '../../../../redux/slices/tables/index.test';
import { useTableContext } from './useTableContext';
import { useTableState } from './useTableState';

vi.mock('react-redux', async original => {
  const actual = (await original()) as object;
  return {
    ...actual,
    useSelector: vi.fn().mockImplementation(fn => fn({ tables: [mockTable] })),
  };
});

vi.mock('./useTableContext', () => ({
  useTableContext: vi.fn(),
}));

const useTableContextMock = useTableContext as MockedFunction<typeof useTableContext>;

describe('useTableState', () => {
  it('should return table', () => {
    useTableContextMock.mockImplementationOnce(() => ({ id: 'DUMMY' }) as any);
    expect(useTableState(table => table)).toEqual(mockTable);
  });
  it('should return table prop', () => {
    useTableContextMock.mockImplementationOnce(() => ({ id: 'DUMMY' }) as any);
    expect(useTableState(table => table.sortColumn)).toEqual('id');
  });
  it('should throw', () => {
    useTableContextMock.mockImplementationOnce(() => ({ id: 'INVALID' }) as any);
    expect(() => useTableState(table => table.filter)).toThrow(
      "Failed to retrieve state for table 'INVALID'",
    );
  });
});
