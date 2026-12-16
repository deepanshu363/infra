import { AjaxEpicDependencies } from '../../helpers/types';
import {
  FETCH_LOGS,
  FETCH_LOGS_FULFILLED,
  FETCH_LOGS_REJECTED,
  RESET_LOGS,
} from '../../slices/logs';
import { filter, catchError, switchMap, takeUntil } from 'rxjs/operators';
import { Observable, of } from 'rxjs';
import { parseRejectedResponse } from '../../helpers/ajaxEpicFactory';
import { PayloadAction } from '@reduxjs/toolkit';
import { REAUTHENTICATE } from '../../actions/user';
import { RootState } from '../../store';
import { StateObservable } from 'redux-observable';

export const fetchLogsEpic = (
  action$: Observable<PayloadAction>,
  state$: StateObservable<RootState>,
  { ajax, requestFactory }: AjaxEpicDependencies,
) =>
  action$.pipe(
    filter(action => FETCH_LOGS.match(action)),
    switchMap(() => {
      const request = requestFactory(
        'GET',
        `Build/ConsoleLog?BuildRecordId=${state$.value.build.report.data.BuildRecordID}&Start=${state$.value.logs.size}`,
      );
      request.responseType = 'text';
      return ajax(request).pipe(
        switchMap(response => {
          const size = Number(response.xhr.getResponseHeader('x-text-size'));
          const more = Boolean(response.xhr.getResponseHeader('x-more-data'));
          const logs = response.response;
          return of(FETCH_LOGS_FULFILLED({ logs, size, more }));
        }),
        takeUntil(action$.pipe(filter(RESET_LOGS.match))),
        catchError(err => {
          if (err.status === 401) {
            return of(REAUTHENTICATE());
          } else if (err.status === 503) {
            return of(FETCH_LOGS_REJECTED('Unable to connect to the build system'));
          } else {
            // Response is text and needs to be converted to JSON
            let response;
            try {
              response = JSON.parse(err?.xhr?.response);
            } catch {
              response = 'Unknown error';
            }
            return of(FETCH_LOGS_REJECTED(parseRejectedResponse({ response })));
          }
        }),
      );
    }),
  );
