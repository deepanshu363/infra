import { CLOSE_TOAST, TOAST } from '../../slices/toast';
import { Observable, delay, filter, mergeMap, of, switchMap } from 'rxjs';
import { PayloadAction } from '@reduxjs/toolkit';

export const closeToastEpic = (action$: Observable<PayloadAction<any>>) =>
  action$.pipe(
    filter(TOAST.match),
    filter(action => Boolean(action.payload.duration)),
    mergeMap(action => of(action).pipe(delay(action.payload.duration ?? 0))),
    switchMap(action => of(CLOSE_TOAST(action.payload.id))),
  );
