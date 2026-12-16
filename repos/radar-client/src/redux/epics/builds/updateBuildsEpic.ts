import { AnyAction } from '@reduxjs/toolkit';
import { merge, Observable, of } from 'rxjs';
import { debounceTime, filter, switchMap } from 'rxjs/operators';
import {
  BUILDS_TABLE_SET_FILTER,
  BUILDS_TABLE_SET_PAGE_NUMBER,
  BUILDS_TABLE_SET_PAGE_SIZE,
  BUILDS_TABLE_SET_SORT_COLUMN,
  FETCH_BUILDS,
} from '../../slices/builds';

/**
 * Execute a reload of the builds in the table,
 * when the pagination, sorting or filtering change.
 * For filtering debounce the reload by 500ms to avoid
 * overwhelming the server with requests.
 *
 * De-coupling component rendering from redux actions
 * this way, allows for more efficient rendering,
 * as well as simplified implementation of debounce.
 */
export const updateBuildsEpic = (action$: Observable<AnyAction>) =>
  merge(
    action$.pipe(filter(BUILDS_TABLE_SET_FILTER.match), debounceTime(500)),
    action$.pipe(
      filter(value =>
        [
          BUILDS_TABLE_SET_SORT_COLUMN,
          BUILDS_TABLE_SET_PAGE_NUMBER,
          BUILDS_TABLE_SET_PAGE_SIZE,
        ].some(action => action.match(value)),
      ),
    ),
  ).pipe(switchMap(() => of(FETCH_BUILDS())));
