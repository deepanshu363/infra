import { NAVIGATE } from '../actions/url';
import { PayloadAction } from '@reduxjs/toolkit';
import { tap, filter } from 'rxjs/operators';
import { Observable } from 'rxjs';
import { navigate } from 'wouter/use-browser-location';

export const navigateEpic = (action$: Observable<PayloadAction<string>>) =>
  action$.pipe(
    filter(NAVIGATE.match),
    tap(action => navigate(action.payload)),
    filter(() => false),
  );
