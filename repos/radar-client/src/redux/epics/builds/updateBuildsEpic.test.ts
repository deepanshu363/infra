import { testScheduler } from '../../../test/testScheduler';
import {
  BUILDS_TABLE_SET_FILTER,
  BUILDS_TABLE_SET_PAGE_NUMBER,
  BUILDS_TABLE_SET_PAGE_SIZE,
  BUILDS_TABLE_SET_SORT_COLUMN,
  FETCH_BUILDS,
} from '../../slices/builds';
import { updateBuildsEpic } from './updateBuildsEpic';
import { it } from 'vitest';

[
  { from: () => BUILDS_TABLE_SET_FILTER(''), frame: '-'.repeat(500) + 'a' },
  { from: () => BUILDS_TABLE_SET_SORT_COLUMN(''), frame: 'a' },
  { from: () => BUILDS_TABLE_SET_PAGE_NUMBER(0), frame: 'a' },
  { from: () => BUILDS_TABLE_SET_PAGE_SIZE(0), frame: 'a' },
].forEach(test => {
  it(`should map to FETCH_BUILDS`, () => {
    testScheduler().run(({ hot, expectObservable }) => {
      const action$ = hot('a', { a: test.from() });
      const output$ = updateBuildsEpic(action$);
      expectObservable(output$).toBe(test.frame, {
        a: FETCH_BUILDS(),
      });
    });
  });
});
