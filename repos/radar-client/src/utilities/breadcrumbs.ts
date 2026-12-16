import { getRoutes } from '../routes/App';
import { Path, RouteDefinition } from '../routes/types';

/**
 * Parses the route definitions depth first into a flat list
 * of routes that can be matched for generating the breadcrumbs
 *
 * @param routes The route definitions to parse
 * @param current The current path, for recursive invocations
 * @param results The accumulator of parsed routes that will be returned
 * @returns The parsed routes
 */
export const parseRoutes = (
  routes: RouteDefinition[] | undefined,
  current: Path[] = [],
  results: Path[][] = [],
) => {
  if (routes) {
    for (const route of routes) {
      if (route.path) {
        parseRoutes(route.children, [...current, ...route.path], results);
      } else {
        parseRoutes(route.children, current, results);
      }
    }
  } else {
    results.push(current);
  }
  return results.filter(result => result.length > 0);
};

/**
 * Returns the root array of crumbs with a link to the home page,
 * including the environment we are running in, if applicable.
 */
export const getRoot = () => {
  let label = 'Radar ';
  const env = import.meta.env.VITE_ENVIRONMENT;
  if (env === 'local') {
    label += 'Local ';
  } else if (env === 'development') {
    label += 'Dev ';
  } else if (env === 'staging') {
    label += 'Qa ';
  } else {
    label += '';
  }
  label += import.meta.env.VITE_APP_VERSION;
  return [{ to: '/', children: label }];
};

/**
 * Parses the current location based on the route definitions from `App.tsx`
 * to produce an array of crumbs that will be displayed in the header.
 *
 * @param location The current location
 * @returns An array of parsed crumbs that will be displayed in the header
 */
export const parseLocation = (location: string) => {
  const parts = location.split('/').filter(Boolean);
  const parsed = parseRoutes(getRoutes());
  // Find first matching route
  const route = parsed.find(route =>
    route.every((part, index) => {
      if (part.value[0] !== ':' && !part.optional) {
        // Don't match dynamic values
        return part.value === parts[index];
      } else {
        // No need to check anything else
        return true;
      }
    }),
  );
  let url = '';
  const crumbs = getRoot();
  if (route) {
    // If route was matched, iterate over the location path
    // and build the url incrementally, while adding only
    // the parts that should be displayed to the crumbs.
    parts.forEach((part, index) => {
      url += '/' + part;
      if (route[index] && !route[index].hide) {
        crumbs.push({ to: url, children: decodeURIComponent(part) });
      }
    });
  }
  return crumbs;
};
