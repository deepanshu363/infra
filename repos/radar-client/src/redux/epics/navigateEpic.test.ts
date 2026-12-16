import { describe, expect, it, vi } from 'vitest';
import { NAVIGATE } from '../actions/url';
import { navigateEpic } from './navigateEpic';
import { TestScheduler } from 'rxjs/testing';
import { navigate } from 'wouter/use-browser-location';

vi.mock('wouter/use-browser-location', () => ({
  navigate: vi.fn(),
}));

describe('navigate epics', () => {
  it(`should navigate`, () => {
    new TestScheduler((actual, expected) => {
      expect(actual).toEqual(expected);
      expect(navigate).toHaveBeenCalledTimes(1);
      expect(navigate).toHaveBeenCalledWith('/home');
    }).run(({ hot, expectObservable }) => {
      const action$ = hot('-a', { a: NAVIGATE('/home') });
      const output$ = navigateEpic(action$);
      expectObservable(output$).toBe('-', {});
    });
  });
});
