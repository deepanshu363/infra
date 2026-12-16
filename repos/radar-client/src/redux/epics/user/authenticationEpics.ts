import { Action, PayloadAction } from '@reduxjs/toolkit';
import { AnyEpic } from '../../helpers/types';
import { deleteToken, setToken } from '../../../utilities/cookies';
import { LOGIN_FULFILLED, LOGIN_REJECTED } from '../../slices/user';
import { LoginResponse } from '../../slices/user/types';
import { LOGOUT } from '../../actions/user';
import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';
import { navigate } from 'wouter/use-browser-location';
import { Observable, filter, map, tap } from 'rxjs';
import { RootState } from '../../store';
import { StateObservable } from 'redux-observable';
import { TOAST_ERROR, TOAST_INFO } from '../../slices/toast';

export const authenticationEpics: AnyEpic[] = [
  mapActionsWithDifferentPayloads(LOGIN_REJECTED, TOAST_ERROR, payload => ({
    title: payload,
  })),
  (action$: Observable<PayloadAction<LoginResponse>>, state$: StateObservable<RootState>) =>
    action$.pipe(
      filter(LOGIN_FULFILLED.match),
      tap(action => {
        setToken(action.payload.Token);
        navigate(state$.value.user.signInForm.returnUrl);
      }),
      filter(() => false),
    ),
  (action$: Observable<Action>) =>
    action$.pipe(
      filter(LOGOUT.match),
      map(() => {
        deleteToken();
        return { type: 'EMPTY', payload: '' };
      }),
    ),
  mapActionsWithDifferentPayloads(LOGOUT, TOAST_INFO, () => ({
    title: 'You have been signed out.',
  })),
];
