import { AjaxRequest } from 'rxjs/ajax';
import { getToken } from '../../utilities/cookies';
import { RequestFactory, UrlProvider } from './types';

/**
 * Radar-backend API root
 */
const SERVER_ROOT = import.meta.env.VITE_API_SERVER;

/**
 * Generates An AJAX request given an HTTP request
 * method, a URL provider and a payload
 */
export const requestFactory: RequestFactory = <M>(
  method: 'GET' | 'POST',
  provider: UrlProvider<M>,
  body: M = {} as M,
): AjaxRequest => {
  const token = getToken();
  let url;
  if (typeof provider === 'string') {
    url = provider;
  } else if (typeof provider === 'function') {
    url = provider(body);
  } else {
    // type of provider is Api
    url = `${provider.controller}/${provider.method}`;
  }
  if (!url.startsWith(SERVER_ROOT)) {
    url = SERVER_ROOT + url;
  }
  if (method === 'GET') {
    return {
      url,
      method,
      headers: {
        Authorization: `Bearer ${token}`,
      },
      async: true,
      crossDomain: true,
      responseType: 'json',
      timeout: 0,
      // This relates to cookies, but we use a `Bearer` token
      withCredentials: false,
    };
  } else {
    return {
      url,
      method,
      body,
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      async: true,
      crossDomain: true,
      responseType: 'json',
      timeout: 0,
      // This relates to cookies, but we use a `Bearer` token
      withCredentials: false,
    };
  }
};
