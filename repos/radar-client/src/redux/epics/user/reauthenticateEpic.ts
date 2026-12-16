import { Action } from '@reduxjs/toolkit';
import { CANCEL } from '../../actions/cancel';
import { deleteToken } from '../../../utilities/cookies';
import { map, take, startWith, filter } from 'rxjs/operators';
import { Observable } from 'rxjs';
import { REAUTHENTICATE } from '../../actions/user';

/**
 * Epic to handle HTTP 401 server responses
 */
export const reauthenticateEpic = (action$: Observable<Action>) =>
  action$.pipe(
    filter(REAUTHENTICATE.match),
    map(() => {
      deleteToken();
      const next = encodeURIComponent(window.location.pathname + window.location.hash);
      window.location.replace(`/Auth/SignIn?Next=${next}`);
      return { type: 'EMPTY', payload: undefined };
    }),
    take(1), // Only process one logout action, ignore others
    startWith(CANCEL()), // Cancel other epics
  );
