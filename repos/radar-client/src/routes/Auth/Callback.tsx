import { useEffect } from 'react';
import queryString from 'query-string';

/**
 * Callback component
 * SSO login redirects to this page
 */
export const Callback = () => {
  const query = queryString.parse(window.location.search);
  const next = (query.Next || '/') + window.location.hash;
  useEffect(() => {
    window.history.pushState(null, '', next);
  }, [next]);
  return null;
};
