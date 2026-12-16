import {
  ActionCreatorWithoutPayload,
  ActionCreatorWithPayload,
  PayloadAction,
} from '@reduxjs/toolkit';
import { StateObservable } from 'redux-observable';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { RootState } from '../store';

/**
 * Listens for an action and dispatches another action when a match is found.
 * For use when the target action does not require a payload.
 *
 * @param from Source action
 * @param to Target action
 * @param when A function to filter the matching source actions based on payload and state
 * @returns A new epic
 */
export const mapActionsWithoutPayloads =
  <F>(
    from: ActionCreatorWithPayload<F>,
    to: ActionCreatorWithoutPayload,
    when: (f: F, state: RootState) => boolean = () => true,
  ) =>
  (action$: Observable<PayloadAction<F>>, state$: StateObservable<RootState>) =>
    action$.pipe(
      filter(a => from.match(a) && when(a.payload, state$.value)),
      map(() => to()),
    );

/**
 * Listens for an action and dispatches another action when a match is found.
 * For use when the target action requires a different payload to the source action.
 *
 * @param from Source action
 * @param to Target action
 * @param payload A function to create the payload for the target action based on source
 *                payload and state
 * @param when A function to filter the matching source actions based on payload and state
 * @returns A new epic
 */
export const mapActionsWithDifferentPayloads =
  <F, T>(
    from: ActionCreatorWithPayload<F>,
    to: ActionCreatorWithPayload<T>,
    payload: (f: F, state: RootState) => T,
    when: (f: F, state: RootState) => boolean = () => true,
  ) =>
  (action$: Observable<PayloadAction<F>>, state$: StateObservable<RootState>) =>
    action$.pipe(
      filter(a => from.match(a) && when(a.payload, state$.value)),
      map(a => to(payload(a.payload, state$.value))),
    );

/**
 * Listens for an action and dispatches another action when a match is found.
 * For use when the target action requires the same payload as the source action.
 *
 * @param from Source action
 * @param to Target action
 * @param when A function to filter the matching source actions based on payload and state
 * @returns A new epic
 */
export const mapActionsWithSamePayloads = <T>(
  from: ActionCreatorWithPayload<T>,
  to: ActionCreatorWithPayload<T>,
  when: (f: T, state: RootState) => boolean = () => true,
) => mapActionsWithDifferentPayloads(from, to, a => a, when);
