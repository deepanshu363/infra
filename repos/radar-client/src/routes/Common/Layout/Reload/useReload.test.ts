import { createAction } from '@reduxjs/toolkit';
import { MockedFunction, describe, expect, it, vi } from 'vitest';
import { useEffect } from 'react';
import { useReload } from './useReload';
import { useReloadContext } from './useReloadContext';

vi.mock('react', () => ({ useEffect: vi.fn() }));
const useEffectMock = useEffect as MockedFunction<typeof useEffect>;
vi.mock('./useReloadContext', () => ({ useReloadContext: vi.fn() }));
const useReloadContextMock = useReloadContext as MockedFunction<typeof useReloadContext>;

describe('useReload', () => {
  it('should call eseEffect', () => {
    const setValues = vi.fn();
    const fetching = vi.fn();
    useReloadContextMock.mockImplementation(() => ({ setValues }));
    const action = createAction('DUMMY');
    useReload('test', action, fetching);
    expect(useEffectMock.mock.calls.length).toBe(1);
    expect(useEffectMock.mock.calls[0][1]).toEqual([]);
    const retval = useEffectMock.mock.calls[0][0]() as Function;
    expect(setValues).toHaveBeenCalledWith({ name: 'test', action, fetching });
    retval();
    expect(setValues).toHaveBeenCalledWith(undefined);
    expect(setValues).toHaveBeenCalledTimes(2);
  });
});
