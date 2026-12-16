import { FETCH_USER_PERMISSIONS } from '../../slices/user';
import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import {
  ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_FULFILLED,
} from '../../slices/permissions';

// Reload the list of current user's permissions
// when the permissions groups are updated
export const reloadUserPermissionsEpics = [
  mapActionsWithoutPayloads(ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED, FETCH_USER_PERMISSIONS),
  mapActionsWithoutPayloads(ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED, FETCH_USER_PERMISSIONS),
  mapActionsWithoutPayloads(ADD_USERS_TO_GROUP, FETCH_USER_PERMISSIONS),
  mapActionsWithoutPayloads(REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED, FETCH_USER_PERMISSIONS),
  mapActionsWithoutPayloads(
    REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED,
    FETCH_USER_PERMISSIONS,
  ),
  mapActionsWithoutPayloads(REMOVE_USERS_FROM_GROUP_FULFILLED, FETCH_USER_PERMISSIONS),
];
