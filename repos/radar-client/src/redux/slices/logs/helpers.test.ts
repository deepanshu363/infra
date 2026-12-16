import { describe, expect, it } from 'vitest';
import { initialState } from '.';
import { applyQuery } from './helpers';
import { LogsState } from './types';

describe('applyQuery', () => {
  it('should do nothing', () => {
    const state = { ...initialState };
    applyQuery(state);
    expect(state).toEqual(initialState);
  });
  it('should split logs', () => {
    const actual: LogsState = {
      fetching: false,
      error: '',
      logs: '[INFO] Something here\n[WARN] Some other thing here\r\n[ERROR] Something else\n',
      lines: [],
      size: 0,
      more: false,
      query: '',
      current: 0,
      matches: [],
      scroll: {
        offset: 0,
        bottom: true,
      },
    };

    const expected: LogsState = {
      fetching: false,
      error: '',
      lines: [
        [
          {
            match: false,
            value: '[INFO] Something here',
          },
        ],
        [
          {
            match: false,
            value: '[WARN] Some other thing here',
          },
        ],
        [
          {
            match: false,
            value: '[ERROR] Something else',
          },
        ],
      ],
      logs: '[INFO] Something here\n[WARN] Some other thing here\r\n[ERROR] Something else\n',
      matches: [],
      size: 0,
      more: false,
      query: '',
      current: 0,
      scroll: {
        offset: 0,
        bottom: true,
      },
    };
    applyQuery(actual);
    expect(actual).toEqual(expected);
  });
  it('should apply query', () => {
    const actual: LogsState = {
      fetching: false,
      error: '',
      logs: '[INFO] Something here\n[WARN] Some other thing here\r\nSomething [ERROR] something else\n',
      lines: [],
      size: 0,
      more: false,
      query: 'SomeThing',
      current: 0,
      matches: [],
      scroll: {
        offset: 0,
        bottom: true,
      },
    };
    const expected: LogsState = {
      fetching: false,
      error: '',
      lines: [
        [
          {
            match: false,
            value: '[INFO] ',
          },
          {
            match: true,
            value: 'Something',
          },
          {
            match: false,
            value: ' here',
          },
        ],
        [
          {
            match: false,
            value: '[WARN] Some other thing here',
          },
        ],
        [
          {
            match: true,
            value: 'Something',
          },
          {
            match: false,
            value: ' [ERROR] ',
          },
          {
            match: true,
            value: 'something',
          },
          {
            match: false,
            value: ' else',
          },
        ],
      ],
      logs: '[INFO] Something here\n[WARN] Some other thing here\r\nSomething [ERROR] something else\n',
      matches: [0, 2],
      size: 0,
      more: false,
      query: 'SomeThing',
      current: 1,
      scroll: {
        offset: 0,
        bottom: true,
      },
    };
    applyQuery(actual);
    expect(actual).toEqual(expected);
  });
});
