import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import {
  ADD_PRODUCT_USERS_FULFILLED,
  REMOVE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_FULFILLED,
} from '../../slices/permissions';
import {
  AddProductUserRequest,
  RemoveProductUserRequest,
  UpdateProductUserRequest,
  User,
} from '../../slices/permissions/types';
import { FETCH_USER_PERMISSIONS } from '../../slices/user';
import { RootState } from '../../store';

const withSelf =
  <T>(fn: (payload: T, self: User) => boolean) =>
  (payload: T, state: RootState) => {
    const self = state.permissions.users.find(
      u => u.name.toLowerCase() === state.user.username.toLowerCase(),
    );
    if (!self) {
      return false;
    }
    return fn(payload, self);
  };

export const reloadUserPermissionsEpics = [
  mapActionsWithoutPayloads(
    UPDATE_PRODUCT_USER_FULFILLED,
    FETCH_USER_PERMISSIONS,
    withSelf((payload: UpdateProductUserRequest, self) => self && payload.userId === self.id),
  ),
  mapActionsWithoutPayloads(
    ADD_PRODUCT_USERS_FULFILLED,
    FETCH_USER_PERMISSIONS,
    withSelf(
      (payload: AddProductUserRequest, self) => self && payload.userIds.indexOf(self.id) !== -1,
    ),
  ),
  mapActionsWithoutPayloads(
    REMOVE_PRODUCT_USER_FULFILLED,
    FETCH_USER_PERMISSIONS,
    withSelf(
      (payload: RemoveProductUserRequest, self) => self && payload.userIds.indexOf(self.id) !== -1,
    ),
  ),
];
