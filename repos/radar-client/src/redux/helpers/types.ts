import { AjaxRequest, AjaxResponse } from 'rxjs/ajax';
import { Epic } from 'redux-observable';
import { Observable } from 'rxjs';
import { PayloadAction } from '@reduxjs/toolkit';
import { RootState } from '../store';

/**
 * Epic of any payload action and root application state
 */
export type AnyEpic = Epic<PayloadAction<any>, PayloadAction<any>, RootState>;

/**
 * Generic type for data fetch states
 */
export type Fetch<T> = {
  fetching: boolean;
  error: string;
  data: T;
};

/**
 * Describes an API endpoint and the type of action that it performs.
 * Used to perform requests and for displaying authorization hints to users.
 */
export type Api = {
  action: string;
  controller: string;
  method: string;
};

/**
 * The URL provider.
 * Either a string containing the URL directly
 * or a method that returns the URL given the request payload
 */
export type UrlProvider<T> = ((payload: T) => string) | string | Api;

/**
 * Generates URLs given an HTTP request method,
 * a provider and a payload
 */
export type RequestFactory = <M>(
  method: 'GET' | 'POST',
  provider: UrlProvider<M>,
  body?: M,
) => AjaxRequest;

/**
 * Dependencies for an AJAX epic
 */
export type AjaxEpicDependencies = {
  ajax: (request: AjaxRequest) => Observable<AjaxResponse<any>>;
  requestFactory: RequestFactory;
};
