import { AnyAction } from '@reduxjs/toolkit';
import { Observable, of } from 'rxjs';
import { filter, switchMap, debounceTime } from 'rxjs/operators';
import { FETCH_LOGS, FETCH_LOGS_FULFILLED } from '../../slices/logs';

/**
 * This epic dispatches another `FETCH_LOGS` action
 * after `FETCH_LOGS_FULFILLED` if the payload has
 * the `more` field set to `true`.
 *
 * This is to continue to load the logs from the server
 * while the build is executing at a 4 second interval.
 */
export const updateLogsEpic = (action$: Observable<AnyAction>) =>
  action$.pipe(
    filter(FETCH_LOGS_FULFILLED.match),
    filter(a => a.payload.more),
    debounceTime(4000),
    switchMap(() => of(FETCH_LOGS())),
  );
