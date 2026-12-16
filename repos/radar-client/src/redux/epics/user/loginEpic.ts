import { AjaxEpicDependencies } from '../../helpers/types';
import { catchError, filter, map, switchMap } from 'rxjs/operators';
import { LOGIN, LOGIN_FULFILLED, LOGIN_REJECTED } from '../../slices/user';
import { LoginResponse } from '../../slices/user/types';
import { Observable, of } from 'rxjs';
import { PayloadAction } from '@reduxjs/toolkit';
import { RootState } from '../../store';
import { StateObservable } from 'redux-observable';

export const loginEpic = (
  action$: Observable<PayloadAction<any>>,
  state$: StateObservable<RootState>,
  { ajax, requestFactory }: AjaxEpicDependencies,
) =>
  action$.pipe(
    filter(LOGIN.match),
    switchMap(() => {
      const request = requestFactory('POST', 'Membership/Authenticate', {
        username: state$.value.user.signInForm.username,
        password: state$.value.user.signInForm.password,
      });
      return ajax(request).pipe(
        map(payload => LOGIN_FULFILLED(payload.response as LoginResponse)),
        catchError(err => {
          if (err.status === 401) {
            return of(LOGIN_REJECTED('Incorrect username or password.'));
          } else {
            return of(LOGIN_REJECTED('An error occurred while signing you in.'));
          }
        }),
      );
    }),
  );
