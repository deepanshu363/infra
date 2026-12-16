import { AnyEpic, Api } from '../redux/helpers/types';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { PayloadAction } from '@reduxjs/toolkit';
import { RootState } from '../redux/store';
import { StateObservable } from 'redux-observable';
import { Subject } from 'rxjs';
import { testScheduler } from './testScheduler';

export type EpicTest = {
  name: string;
  state?: any;
  hot: [string, { [marble: string]: PayloadAction<any> }];
  cold?: [string, { [marble: string]: any }?, { [marble: string]: any }?];
  output: [string, { [marble: string]: PayloadAction<any> }?];
  request?: (string | number | Api)[];
  effect?: () => void;
};

export const epicTester = (epic: { [key: string]: AnyEpic }, tests: EpicTest[]) => {
  const name = Object.keys(epic)[0];
  describe(`Epic ${name}`, () => {
    beforeEach(() => {
      vi.clearAllMocks();
    });
    tests.forEach(test => {
      it(`should perform ${test.name}`, () => {
        const requestFactory = vi.fn().mockImplementation(() => ({}));
        testScheduler().run(({ hot, cold, expectObservable }) => {
          const action$ = hot(...test.hot);
          const state$ = new StateObservable<RootState>(new Subject(), test.state || {});
          const dependencies = {
            ajax: () => (test.cold ? cold(...test.cold) : null),
            requestFactory,
          };
          const output$ = epic[name](action$, state$, dependencies);
          expectObservable(output$).toBe(...test.output);
        });
        if (test.request) {
          expect(requestFactory).toHaveBeenCalledTimes(1);
          expect(requestFactory).toHaveBeenCalledWith(...test.request);
        }
        if (test.effect) {
          // Let the test check for side effects
          test.effect();
        }
      });
    });
  });
};
