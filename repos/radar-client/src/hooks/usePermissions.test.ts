import { describe, beforeEach, it, expect, vi, MockedFunction } from 'vitest';
import { isAllowed } from './helpers/permissions';
import { usePermission, usePermissions } from './usePermissions';
import { useSelector } from 'react-redux';

vi.mock('./helpers/permissions', async original => {
  const actual = (await original()) as object;
  return {
    ...actual,
    isAllowed: vi.fn().mockImplementation(() => 'RESULT'),
  };
});
vi.mock('react-redux', () => ({
  useSelector: vi.fn().mockImplementation(() => 'PERMISSIONS'),
  shallowEqual: 'SHALLOW_EQUAL',
}));

describe('usePermission', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });
  it('should get permissions from state and call isAllowed without product', () => {
    expect(usePermission({ controller: 'Dummy', method: 'Method1', action: 'DO' })).toBe('RESULT');
    expect(useSelector).toHaveBeenCalledTimes(1);
    expect(useSelector).toHaveBeenCalledWith(expect.any(Function), 'SHALLOW_EQUAL');
    expect(
      (useSelector as MockedFunction<typeof useSelector>).mock.calls[0][0]({
        user: { userPermissions: 'USER_PERMISSIONS' },
      }),
    ).toBe('USER_PERMISSIONS');
    expect(isAllowed).toHaveBeenCalledTimes(1);
    expect(isAllowed).toHaveBeenCalledWith('PERMISSIONS', 'DummyController/Method1', undefined);
  });
  it('should get permissions from state and call isAllowed with product', () => {
    expect(usePermission({ controller: 'Dummy', method: 'Method1', action: 'DO' }, 123)).toBe(
      'RESULT',
    );
    expect(useSelector).toHaveBeenCalledTimes(1);
    expect(useSelector).toHaveBeenCalledWith(expect.any(Function), 'SHALLOW_EQUAL');
    expect(isAllowed).toHaveBeenCalledTimes(1);
    expect(isAllowed).toHaveBeenCalledWith('PERMISSIONS', 'DummyController/Method1', 123);
  });
});

describe('usePermissions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });
  it('should get permissions from state and call isAllowed without product', () => {
    expect(
      usePermissions([
        { controller: 'Dummy', method: 'Method1', action: 'DO' },
        { controller: 'Dummy', method: 'Method2', action: 'DO' },
      ]),
    ).toEqual([
      { controller: 'Dummy', method: 'Method1', action: 'DO', allowed: 'RESULT' },
      { controller: 'Dummy', method: 'Method2', action: 'DO', allowed: 'RESULT' },
    ]);
    expect(useSelector).toHaveBeenCalledTimes(1);
    expect(useSelector).toHaveBeenCalledWith(expect.any(Function), 'SHALLOW_EQUAL');
    expect(
      (useSelector as MockedFunction<typeof useSelector>).mock.calls[0][0]({
        user: { userPermissions: 'USER_PERMISSIONS' },
      }),
    ).toBe('USER_PERMISSIONS');
    expect(isAllowed).toHaveBeenCalledTimes(2);
    expect(isAllowed).toHaveBeenCalledWith('PERMISSIONS', 'DummyController/Method1', undefined);
    expect(isAllowed).toHaveBeenCalledWith('PERMISSIONS', 'DummyController/Method2', undefined);
  });
  it('should get permissions from state and call isAllowed with product', () => {
    expect(
      usePermissions(
        [
          { controller: 'Dummy', method: 'Method1', action: 'DO' },
          { controller: 'Dummy', method: 'Method2', action: 'DO' },
        ],
        123,
      ),
    ).toEqual([
      { controller: 'Dummy', method: 'Method1', action: 'DO', allowed: 'RESULT' },
      { controller: 'Dummy', method: 'Method2', action: 'DO', allowed: 'RESULT' },
    ]);
    expect(useSelector).toHaveBeenCalledTimes(1);
    expect(useSelector).toHaveBeenCalledWith(expect.any(Function), 'SHALLOW_EQUAL');
    expect(isAllowed).toHaveBeenCalledTimes(2);
    expect(isAllowed).toHaveBeenCalledWith('PERMISSIONS', 'DummyController/Method1', 123);
    expect(isAllowed).toHaveBeenCalledWith('PERMISSIONS', 'DummyController/Method2', 123);
  });
});
