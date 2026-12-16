import { StateObservable } from 'redux-observable';
import { AjaxEpicDependencies } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { catchError, filter, map, switchMap, takeUntil } from 'rxjs/operators';
import { Observable, of } from 'rxjs';
import { parseRejectedResponse } from '../../helpers/ajaxEpicFactory';
import { PayloadAction } from '@reduxjs/toolkit';
import { REAUTHENTICATE } from '../../actions/user';
import { RootState } from '../../store';
import {
  FETCH_SERVER_BY_PRODUCT,
  FETCH_SERVER_FULFILLED,
  FETCH_SERVER_NOT_FOUND,
  FETCH_SERVER_REJECTED,
} from '../../slices/servers';

export const serverUrlProvider = (id: number) => `product/server?productId=${id}`;

export const fetchServerByProductEpic = (
  action$: Observable<PayloadAction<number>>,
  _: StateObservable<RootState>,
  { ajax, requestFactory }: AjaxEpicDependencies,
) =>
  action$.pipe(
    filter(FETCH_SERVER_BY_PRODUCT.match),
    switchMap(action => {
      const request = requestFactory('GET', serverUrlProvider, action.payload);
      return ajax(request).pipe(
        map(response => FETCH_SERVER_FULFILLED(response.response)),
        takeUntil(action$.pipe(filter(CANCEL.match))),
        catchError(err => {
          if (err.status === 401) {
            return of(REAUTHENTICATE());
          } else if (err.status === 404) {
            return of(FETCH_SERVER_NOT_FOUND());
          }
          return of(FETCH_SERVER_REJECTED(parseRejectedResponse(err)));
        }),
      );
    }),
  );
