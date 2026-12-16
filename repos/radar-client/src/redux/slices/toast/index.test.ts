import { describe, expect, it } from 'vitest';
import { TOAST, CLOSE_TOAST, CLOSE_ALL_TOASTS, initialState } from '.';
import reducer from '.';
import { Toast } from './types';

describe('Redux toast reducer', () => {
  const message: Toast = {
    duration: 10,
    id: 123,
    style: 'info',
    title: 'test title',
    subtitle: 'test subtitle',
  };
  const otherMessage: Toast = {
    ...message,
    id: 234,
  };

  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle TOAST', () => {
    expect(reducer({ data: [message] }, TOAST(otherMessage))).toEqual({
      data: [message, otherMessage],
    });
  });

  it('should handle CLOSE_TOAST', () => {
    expect(reducer({ data: [message, otherMessage] }, CLOSE_TOAST(123))).toEqual({
      data: [otherMessage],
    });
  });

  it('should handle CLOSE_ALL_TOASTS', () => {
    expect(reducer({ data: [message, otherMessage] }, CLOSE_ALL_TOASTS())).toEqual({
      data: [],
    });
  });
});
