import { Action } from '@reduxjs/toolkit';
import { EMPTY, Observable, of } from 'rxjs';
import { FETCH_BUILDS_REJECTED } from '../../slices/builds';
import { filter, switchMap } from 'rxjs/operators';
import { TOAST_ERROR } from '../../slices/toast';
import { oops } from '../../../utilities/messages';
import { RootState } from '../../store';
import { StateObservable } from 'redux-observable';

/**
 * This epic shows error messages when the requests to fetch a list of builds fail,
 * but only if a list of builds was previously loaded. This is because if no builds
 * had been previously loaded, the error message will be displayed instead of
 * the table of builds. Otherwise, here it is shown as a toast.
 */
export const toastEpic = (
  action$: Observable<Action<string>>,
  state$: StateObservable<RootState>,
) =>
  action$.pipe(
    filter(FETCH_BUILDS_REJECTED.match),
    switchMap(action => {
      if (state$.value.builds.builds) {
        return of(TOAST_ERROR({ title: oops('builds', 'fetching'), subtitle: action.payload }));
      } else {
        return EMPTY;
      }
    }),
  );
