import { Action } from '../../slices/build/types';
import { TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';
import { Observable, filter, map } from 'rxjs';
import { ok, oops } from '../../../utilities/messages';
import { PayloadAction } from '@reduxjs/toolkit';
import { RETAIN_FULFILLED, RETAIN_REJECTED } from '../../slices/build';
import { SHOW_MILESTONE_ACTIONS_MODAL } from '../../slices/modals';

/**
 * Responsible for returning the appropriate response
 * when the action of retaining builds permanently is
 * executed.
 * Depending on what the payload contains, a modal or
 * a toast message is displayed.
 */
export const retainResponseEpic = (action$: Observable<PayloadAction<Action[] | string>>) =>
  action$.pipe(
    filter(action => RETAIN_FULFILLED.match(action) || RETAIN_REJECTED.match(action)),
    map(action => {
      if (typeof action.payload === 'string') {
        return TOAST_ERROR({ title: oops('artifact retention'), subtitle: action.payload });
      } else if (action.payload.some(r => r.Type === 'Error')) {
        return SHOW_MILESTONE_ACTIONS_MODAL({
          actions: action.payload,
          type: 'Error',
        });
      } else if (action.payload.some(r => r.Type === 'Warning')) {
        return SHOW_MILESTONE_ACTIONS_MODAL({
          actions: action.payload,
          type: 'Warning',
        });
      } else {
        return TOAST_SUCCESS({ title: ok('artifact retention', 'updated') });
      }
    }),
  );
