import { Api } from '../../redux/helpers/types';
import { UserPermissions } from '../../redux/slices/user/types';

/**
 * Convert an api object to an endpoint string
 *
 * @param api The api object to convert to an endpoint string
 * @returns The resulting endpoint string
 */
export const apiToEndpoint = (api: Api) => `${api.controller}Controller/${api.method}`;

/**
 * This method implements a permssion check for the currently
 * logged in user against a single API endpoint. Returns true
 * if the user has access, false otherwise.
 *
 * This method should NOT BE USED whenever possible.
 * It is a much better idea to use the usePermission
 * and usePermissions hooks from ../hooks.
 *
 * But since hooks are for functional components only,
 * if you need this functionality in a class component,
 * then you can use this method.
 *
 * @param permissions The current user's permissions
 * @param endpoint The endpoint to check
 * @param productId The product for which to check the permissions
 */
export const isAllowed = (permissions: UserPermissions, endpoint: string, productId?: number) => {
  if (
    permissions.isRoot ||
    permissions.global.map(permission => permission.toLowerCase()).includes(endpoint.toLowerCase())
  ) {
    return true;
  } else if (productId) {
    return permissions.productGroups.some(
      group =>
        group.productIds.includes(productId) &&
        group.permissions
          .map(permission => permission.toLowerCase())
          .includes(endpoint.toLowerCase()),
    );
  } else {
    return false;
  }
};
