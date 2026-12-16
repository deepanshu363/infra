import { PayloadAction } from '@reduxjs/toolkit';
import { StateObservable } from 'redux-observable';
import { Observable, of } from 'rxjs';
import { catchError, filter, map, switchMap, takeUntil } from 'rxjs/operators';
import { CANCEL } from '../../actions/cancel';
import { REAUTHENTICATE } from '../../actions/user';
import { parseRejectedResponse } from '../../helpers/ajaxEpicFactory';
import { AjaxEpicDependencies, Api } from '../../helpers/types';
import {
  UPDATE_PRODUCT,
  UPDATE_PRODUCT_FULFILLED,
  UPDATE_PRODUCT_PAUSED,
  UPDATE_PRODUCT_REJECTED,
  UPDATE_PRODUCT_WITH_CONFIRMATION,
} from '../../slices/launchpad';
import { SHOW_CONFIRMATION_MODAL } from '../../slices/modals';
import { RootState } from '../../store';

export const UPDATE_PRODUCT_API: Api = {
  action: 'update',
  controller: 'product',
  method: 'update',
};

export const updateProductEpic = (
  action$: Observable<PayloadAction>,
  state$: StateObservable<RootState>,
  { ajax, requestFactory }: AjaxEpicDependencies,
) =>
  action$.pipe(
    filter(
      action => UPDATE_PRODUCT.match(action) || UPDATE_PRODUCT_WITH_CONFIRMATION.match(action),
    ),
    switchMap(() => {
      const payload = state$.value.launchpad.product;
      const request = requestFactory('POST', UPDATE_PRODUCT_API, payload);
      return ajax(request).pipe(
        map(() => UPDATE_PRODUCT_FULFILLED()),
        takeUntil(action$.pipe(filter(CANCEL.match))),
        catchError(err => {
          if (err.status === 401) {
            return of(REAUTHENTICATE());
          } else if (err.status === 409) {
            return of(
              UPDATE_PRODUCT_PAUSED(),
              SHOW_CONFIRMATION_MODAL({
                title: 'Are you sure?',
                message:
                  'You are about to reconfigure the Jenkins server instance for the selected product. It will take the instance several minutes to come back online.',
                callback: UPDATE_PRODUCT_WITH_CONFIRMATION,
              }),
            );
          } else {
            return of(UPDATE_PRODUCT_REJECTED(parseRejectedResponse(err)));
          }
        }),
      );
    }),
  );
