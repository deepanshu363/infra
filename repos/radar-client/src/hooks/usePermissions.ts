import { Api } from '../redux/helpers/types';
import { apiToEndpoint, isAllowed } from './helpers/permissions';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from './useSelector';

/**
 * This method implements a permssion check for the currently
 * logged in user against a single API endpoint. Returns true
 * if the user has access, false otherwise.
 *
 * @param api The API to check. See routes/Auth/apis.js
 * @param productId The product for which to check the permissions
 */
export const usePermission = (api: Api, productId?: number) => {
  const permissions = useAppSelector(state => state.user.userPermissions, shallowEqual);
  return isAllowed(permissions, apiToEndpoint(api), productId);
};

/**
 * This method implements a permssion check for the currently
 * logged in user against a collection of API endpoint.
 * Adds a boolean "allowed" field to every api Object passed in.
 *
 * @param apis The APIs to check. See routes/Auth/apis.js
 * @param productId The product for which to check the permissions
 */
export const usePermissions = (apis: Api[], productId?: number) => {
  const permissions = useAppSelector(state => state.user.userPermissions, shallowEqual);
  return apis.map(api => ({
    ...api,
    allowed: isAllowed(permissions, apiToEndpoint(api), productId),
  }));
};
