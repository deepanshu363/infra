import { describe, expect, it } from 'vitest';
import { SET_DARK_THEME } from '.';
import reducer from '.';

describe('theme reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toBe(false);
  });

  it('should handle SET_DARK_THEME when true', () => {
    expect(reducer(false, SET_DARK_THEME(true))).toBe(true);
  });

  it('should handle SET_DARK_THEME when false', () => {
    expect(reducer(true, SET_DARK_THEME(false))).toBe(false);
  });
});
