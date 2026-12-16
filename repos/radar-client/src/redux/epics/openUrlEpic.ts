import { OPEN_URL } from '../actions/url';
import { PayloadAction } from '@reduxjs/toolkit';
import { tap, filter } from 'rxjs/operators';
import { Observable } from 'rxjs';

export const openUrlEpic = (action$: Observable<PayloadAction<string>>) =>
  action$.pipe(
    filter(OPEN_URL.match),
    tap(action => window.open(action.payload, '_blank', 'noopener,noreferrer')),
    filter(() => false),
  );
