/**
 * Returns the full backend url for an api endpoint.
 *
 * @param endpoint The endpoint path
 * @returns The full backend url
 */
export const url = (endpoint: string) => {
  const root = import.meta.env.VITE_API_SERVER;
  return root + endpoint;
};
