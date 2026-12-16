import { it } from 'vitest';
import { testScheduler } from '../../../test/testScheduler';
import {
  FETCH_NAVIGATION_FULFILLED,
  FILTER_NAVIGATION_DATA,
  SET_NAVIGATION_FILTER_TEXT,
} from '../../slices/navigation';
import { filterNavigationEpics } from './filterNavigationEpics';

[
  {
    epic: filterNavigationEpics[0],
    from: SET_NAVIGATION_FILTER_TEXT(''),
    frame: '-'.repeat(200) + 'a',
  },
  {
    epic: filterNavigationEpics[1],
    from: FETCH_NAVIGATION_FULFILLED([]),
    frame: 'a',
  },
].forEach(action => {
  it(`should filter navigation data after ${action.from}`, () => {
    testScheduler().run(({ hot, expectObservable }) => {
      const action$ = hot('a', { a: action.from });
      const output$ = action.epic(action$);
      expectObservable(output$).toBe(action.frame, {
        a: FILTER_NAVIGATION_DATA(),
      });
    });
  });
});
