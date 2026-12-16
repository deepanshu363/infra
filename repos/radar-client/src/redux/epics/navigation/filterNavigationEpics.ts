import { AnyAction } from 'redux';
import { Observable, of } from 'rxjs';
import { debounceTime, filter, switchMap } from 'rxjs/operators';
import {
  FETCH_NAVIGATION_FULFILLED,
  FILTER_NAVIGATION_DATA,
  SET_NAVIGATION_FILTER_TEXT,
} from '../../slices/navigation';

export const filterNavigationEpics = [
  // apply the filter to the navigation data
  // when the filter string changes, but
  // debounce it by 200 ms as it's an
  // expensive operation
  (action$: Observable<AnyAction>) =>
    action$.pipe(
      filter(SET_NAVIGATION_FILTER_TEXT.match),
      debounceTime(200),
      switchMap(() => of(FILTER_NAVIGATION_DATA())),
    ),
  // apply the filter to the navigation data
  // after it is loaded, in case there is
  // a filter string stored in local storage
  (action$: Observable<AnyAction>) =>
    action$.pipe(
      filter(FETCH_NAVIGATION_FULFILLED.match),
      switchMap(() => of(FILTER_NAVIGATION_DATA())),
    ),
];
