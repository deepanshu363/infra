import debounce from 'lodash/debounce';
import { MockedFunction, beforeEach, describe, expect, it, vi } from 'vitest';
import { createAction } from '@reduxjs/toolkit';
import { createDebouncedMiddleware } from './factory';

vi.mock('lodash/debounce', () => ({
  default: vi.fn(),
}));

const mockDebounce = debounce as MockedFunction<typeof debounce>;
const mockDebouncedFunction = vi.fn();
mockDebounce.mockImplementation(() => mockDebouncedFunction as any);

describe('createDebouncedMiddleware', () => {
  const mockActionCreator = createAction<string>('DUMMY_ACTION');
  const mockAction = mockActionCreator('DUMMY_VALUE');
  const mockDispatch = vi.fn();
  const mockStore = {
    dispatch: mockDispatch,
    getState: vi.fn().mockImplementation(() => ({
      navigation: {
        filter: 'DUMMY',
        width: 123,
      },
    })),
  };
  beforeEach(() => {
    vi.clearAllMocks();
  });
  it('should not call through to the callback', () => {
    const callback = vi.fn();
    const middleware = createDebouncedMiddleware([], callback);
    middleware(mockStore)(mockDispatch)(mockAction);
    expect(mockDispatch).toHaveBeenCalledWith(mockAction);
    expect(mockDebounce).toHaveBeenCalledWith(callback, 1000);
    expect(mockDebouncedFunction).not.toHaveBeenCalled();
  });
  it('should call through to the callback', () => {
    const callback = vi.fn();
    const middleware = createDebouncedMiddleware([mockActionCreator], callback);
    middleware(mockStore)(mockDispatch)(mockAction);
    expect(mockDispatch).toHaveBeenCalledWith(mockAction);
    expect(mockDebounce).toHaveBeenCalledWith(callback, 1000);
    expect(mockDebouncedFunction).toHaveBeenCalledWith(mockStore);
  });
});
