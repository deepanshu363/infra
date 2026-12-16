import { beforeEach, describe, expect, it, vi } from 'vitest';
import { applyQuery } from './helpers';
import reducer, {
  FETCH_LOGS,
  FETCH_LOGS_FULFILLED,
  FETCH_LOGS_REJECTED,
  initialState,
  NEXT_MATCH,
  PREV_MATCH,
  RESET_LOGS,
  SET_QUERY,
  SET_SCROLL_BOTTOM,
  SET_SCROLL_OFFSET,
} from '.';

vi.mock('./helpers', () => ({ applyQuery: vi.fn() }));

describe('docker slice', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_LOGS when more', () => {
    expect(reducer({ ...initialState, more: true }, FETCH_LOGS())).toEqual({
      ...initialState,
      more: true,
    });
  });

  it('should handle FETCH_LOGS when not more', () => {
    expect(reducer(initialState, FETCH_LOGS())).toEqual({ ...initialState, fetching: true });
  });

  it('should handle FETCH_LOGS_FULFILLED', () => {
    const payload = {
      logs: 'DUMMY',
      size: 123,
      more: true,
    };
    expect(reducer({ ...initialState, fetching: true }, FETCH_LOGS_FULFILLED(payload))).toEqual({
      ...initialState,
      ...payload,
    });
    expect(applyQuery).toHaveBeenCalledTimes(1);
  });

  it('should handle FETCH_LOGS_REJECTED', () => {
    expect(reducer({ ...initialState, fetching: true }, FETCH_LOGS_REJECTED('OOPS'))).toEqual({
      ...initialState,
      error: 'OOPS',
    });
  });

  it('should handle SET_QUERY', () => {
    expect(reducer(initialState, SET_QUERY('DUMMY'))).toEqual({
      ...initialState,
      query: 'DUMMY',
    });
    expect(applyQuery).toHaveBeenCalledTimes(1);
  });

  it('should handle PREV_MATCH when no matches', () => {
    expect(reducer(initialState, PREV_MATCH())).toEqual(initialState);
  });

  it('should handle PREV_MATCH when matches', () => {
    expect(reducer({ ...initialState, matches: [1, 2, 3] }, PREV_MATCH())).toEqual({
      ...initialState,
      matches: [1, 2, 3],
      current: 3,
    });
  });

  it('should handle PREV_MATCH when matches and current', () => {
    expect(reducer({ ...initialState, matches: [1, 2, 3], current: 2 }, PREV_MATCH())).toEqual({
      ...initialState,
      matches: [1, 2, 3],
      current: 1,
    });
  });

  it('should handle NEXT_MATCH when no matches', () => {
    expect(reducer(initialState, NEXT_MATCH())).toEqual(initialState);
  });

  it('should handle NEXT_MATCH when matches', () => {
    expect(reducer({ ...initialState, matches: [1, 2, 3], current: 1 }, NEXT_MATCH())).toEqual({
      ...initialState,
      matches: [1, 2, 3],
      current: 2,
    });
  });

  it('should handle NEXT_MATCH when matches and current', () => {
    expect(reducer({ ...initialState, matches: [1, 2, 3], current: 3 }, NEXT_MATCH())).toEqual({
      ...initialState,
      matches: [1, 2, 3],
      current: 1,
    });
  });

  it('should handle SET_SCROLL_BOTTOM', () => {
    expect(reducer(initialState, SET_SCROLL_BOTTOM(false))).toEqual({
      ...initialState,
      scroll: { bottom: false, offset: 0 },
    });
  });

  it('should handle SET_SCROLL_OFFSET', () => {
    const lines = [[{ value: 'foo', match: false }], [{ value: 'bar', match: true }]];
    expect(reducer({ ...initialState, lines }, SET_SCROLL_OFFSET())).toEqual({
      ...initialState,
      lines,
      scroll: { bottom: true, offset: 2 },
    });
  });

  it('should handle RESET_LOGS', () => {
    expect(
      reducer(
        {
          fetching: true,
          error: 'OOPS',
          logs: 'DUMMY',
          lines: [[{ value: 'foo', match: false }]],
          size: 123,
          more: true,
          query: 'DUMMY',
          current: 1,
          matches: [1],
          scroll: {
            offset: 1,
            bottom: false,
          },
        },
        RESET_LOGS(),
      ),
    ).toEqual(initialState);
  });
});
