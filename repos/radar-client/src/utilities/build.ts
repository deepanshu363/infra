/**
 * A helper function that creates a build url
 * relative to the builds page.
 *
 * @param {string} component - The component name
 * @param {string} version - The component version
 * @param {string} branch - The scm branch
 * @param {string} build - The build number
 */
export const createBuildUrl = (
  component: string,
  version: string,
  branch: string,
  build: string,
): string => ['', component, version, branch, build].map(encodeURIComponent).join('/');

/**
 * A helper function that creates a build url
 * relative to the application root.
 *
 * @param {string} product - The product name
 * @param {string} component - The component name
 * @param {string} version - The component version
 * @param {string} branch - The scm branch
 * @param {string} build - The build number
 */
export const createFullBuildUrl = (
  product: string,
  component: string,
  version: string,
  branch: string,
  build: string,
): string =>
  ['', 'Product', product, 'Builds', component, version, branch, build]
    .map(encodeURIComponent)
    .join('/');
