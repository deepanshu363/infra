import { mockContext, mockUser } from '../mocks';
import { MockedFunction, describe, expect, it, vi } from 'vitest';
import { mockTable } from '../../../../redux/slices/tables/index.test';
import { User } from '../../../../redux/slices/permissions/types';
import { useTableContext } from './useTableContext';
import { useTableData } from './useTableData';

vi.mock('react-redux', async original => {
  const actual = (await original()) as object;
  return {
    ...actual,
    useSelector: vi.fn().mockImplementation(fn =>
      fn({
        permissions: { users: [mockUser] },
        tables: [mockTable],
      }),
    ),
  };
});
vi.mock('./useTableContext', () => ({
  useTableContext: vi.fn(),
}));

const useTableContextMock = useTableContext as MockedFunction<typeof useTableContext>;

describe('useTableData', () => {
  it('should return count', () => {
    useTableContextMock.mockImplementationOnce(() => mockContext);
    expect(useTableData<User, number>(users => users.length)).toEqual(1);
  });
  it('should return data', () => {
    useTableContextMock.mockImplementationOnce(() => mockContext);
    expect(useTableData(value => value)).toEqual([mockUser]);
  });
  it('should throw', () => {
    useTableContextMock.mockImplementationOnce(() => ({ ...mockContext, id: 'INVALID' }) as any);
    expect(() => useTableData(value => value)).toThrow(
      "Failed to retrieve data for table 'INVALID'",
    );
  });
});
