import { describe, expect, it, vi } from 'vitest';
import { OPEN_URL } from '../actions/url';
import { openUrlEpic } from './openUrlEpic';
import { TestScheduler } from 'rxjs/testing';

vi.spyOn(window, 'open').mockImplementation(() => vi.fn() as any);

describe('open url epics', () => {
  it(`should open url`, () => {
    new TestScheduler((actual, expected) => {
      expect(actual).toEqual(expected);
      expect(window.open).toHaveBeenCalledTimes(1);
      expect(window.open).toHaveBeenCalledWith(
        'http://www.example.com/',
        '_blank',
        'noopener,noreferrer',
      );
    }).run(({ hot, expectObservable }) => {
      const action$ = hot('-a', { a: OPEN_URL('http://www.example.com/') });
      const output$ = openUrlEpic(action$);
      expectObservable(output$).toBe('-', {});
    });
  });
});
