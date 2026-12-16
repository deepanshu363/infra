import {
  ActionCreatorWithPayload,
  ActionCreatorWithoutPayload,
  PayloadAction,
} from '@reduxjs/toolkit';
import { Epic, StateObservable } from 'redux-observable';
import { AjaxEpicDependencies, UrlProvider } from './types';
import { CANCEL } from '../actions/cancel';
import { catchError, filter, map, switchMap, takeUntil } from 'rxjs/operators';
import { Observable, of } from 'rxjs';
import { REAUTHENTICATE } from '../actions/user';
import { RootState } from '../store';

export const PENDING_PAYLOAD_FROM_REQUEST = <T, M>(payload: T, _: RootState) =>
  payload as unknown as M;
export const FULFILLED_PAYLOAD_FROM_REQUEST = <T>(_: any, request: T) => request;
export const FULFILLED_PAYLOAD_FROM_RESPONSE = <T>(response: any, _: T) => response;

export const parseRejectedResponse = <R>(err: any): R => {
  const response = Array.isArray(err?.response) ? err?.response[0] : err?.response;
  return (
    response?.Error ||
    response?.Message ||
    response?.error ||
    response?.message ||
    response ||
    'Unknown error'
  );
};

/**
 * Creates an epic (see `redux-observable`)
 * to handle a HTTP request to the radar server
 *
 * See createAjaxGetEpic() and createAjaxPostEpic() below.
 *
 * @param method The HTTP method to use for making the AJAX request
 * @returns An epic factory configured for your request method
 *
 * The types are:
 * <T> Payload passed to the dispatched action
 * <F> Response passed to the fulfilled action
 * <M> Mapped payload returned from createRequestPayload and passed to the AJAX request
 */
const ajaxEpicFactory =
  (method: 'GET' | 'POST') =>
  <T, F, M, R>(
    urlProvider: UrlProvider<M>,
    action: ActionCreatorWithPayload<T>,
    fulfilled: ActionCreatorWithPayload<F>,
    rejected: ActionCreatorWithPayload<R>,
    cancel: ActionCreatorWithoutPayload = CANCEL,
    createRequestPayload: (payload: T, state: RootState) => M = PENDING_PAYLOAD_FROM_REQUEST,
    createResponsePayload: (response: any, request: T) => F = FULFILLED_PAYLOAD_FROM_RESPONSE,
  ): Epic<PayloadAction<T>, any, RootState, AjaxEpicDependencies> =>
  (
    action$: Observable<PayloadAction<T>>,
    state$: StateObservable<RootState>,
    { ajax, requestFactory }: AjaxEpicDependencies,
  ) =>
    action$.pipe(
      filter(action.match),
      switchMap(action => {
        const payload = createRequestPayload(action.payload, state$.value);
        const request = requestFactory(method, urlProvider, payload);
        return ajax(request).pipe(
          map(response => fulfilled(createResponsePayload(response.response, action.payload))),
          takeUntil(action$.pipe(filter(cancel.match))),
          catchError(err => {
            if (err.status === 401) {
              return of(REAUTHENTICATE());
            }
            return of(rejected(parseRejectedResponse(err)));
          }),
        );
      }),
    );

/**
 * Creates an epic (see `redux-observable`)
 * to handle a HTTP GET request to the radar server
 *
 * @param urlProvider The URL directly or a provider method, see UrlProvider
 * @param action The action to listen for
 * @param fulfilled The action to dispatch when the request is fulfilled
 * @param rejected The action to dispatch when the request is rejected
 * @param cancel The action to listen for the cancellation of this request
 * @param createRequestPayload A function to map any part of the redux state
 * to the request payload
 * @param createResponsePayload A function to map any part of the request
 * or response to the payload of the fulfilled action
 */
export const ajaxGetEpicFactory = ajaxEpicFactory('GET');

/**
 * Creates an epic (see `redux-observable`)
 * to handle a HTTP POST request to the radar server
 *
 * @param urlProvider The URL directly or a provider method, see UrlProvider
 * @param action The action to listen for
 * @param fulfilled The action to dispatch when the request is fulfilled
 * @param rejected The action to dispatch when the request is rejected
 * @param cancel The action to listen for the cancellation of this request
 * @param createRequestPayload A function to map any part of the redux state
 * to the request payload
 * @param createResponsePayload A function to map any part of the request
 * or response to the payload of the fulfilled action
 */
export const ajaxPostEpicFactory = ajaxEpicFactory('POST');
