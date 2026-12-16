import { Redirect, useLocation } from 'wouter';

/**
 * Rewrites a historical product URL to a current URL
 *
 * @param url The product route URL to rewrite
 * @returns The re-written URL
 */
export const rewrite = (url: string) =>
  url
    .split('/')
    .filter(Boolean)
    .slice(1)
    .reduce((prev, next, index) => {
      const separator = index === 1 ? '/Builds/' : '/';
      return prev + separator + next;
    }, '/Product');

/**
 * Redirects from historical product URLs to current URLs.
 *
 * For example:
 *
 * From `/Products/UnicornTears/UnicornTears`
 * to `/Product/UnicornTears/Builds/UnicornTears`
 *
 * See also `App.tsx`
 * See also the test cases for this component
 */
export const HistoricalRedirect = () => {
  const [location] = useLocation();
  const url = rewrite(location);
  return <Redirect to={url} />;
};
