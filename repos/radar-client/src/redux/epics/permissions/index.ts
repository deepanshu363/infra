import { addPermissionsToProductGroupEpic } from './addPermissionsToProductGroupEpic';
import { addPermissionsToUserGroupEpic } from './addPermissionsToUserGroupEpic';
import { addProductUsersEpic } from './addProductUsersEpic';
import { addUsersToGroupEpic } from './addUsersToGroupEpic';
import { createProductGroupEpic } from './createProductGroupEpic';
import { createUserGroupEpic } from './createUserGroupEpic';
import { deleteProductGroupEpic } from './deleteProductGroupEpic';
import { deleteUserGroupEpic } from './deleteUserGroupEpic';
import { editProductGroupEpic } from './editProductGroupEpic';
import { editUserGroupEpic } from './editUserGroupEpic';
import { fetchAllPermissionsEpic } from './fetchAllPermissionsEpic';
import { fetchProductGroupEpic } from './fetchProductGroupEpic';
import { fetchUserGroupEpic } from './fetchUserGroupEpic';
import { toastEpics } from './toastEpics';
import { reloadUserPermissionsEpics } from './reloadUserPermissionsEpics';
import { removePermissionsFromProductGroupEpic } from './removePermissionsFromProductGroupEpic';
import { removePermissionsFromUserGroupEpic } from './removePermissionsFromUserGroupEpic';
import { removeProductUserEpic } from './removeProductUserEpic';
import { removeUsersFromGroupEpic } from './removeUsersFromGroupEpic';
import { updateProductUserEpic } from './updateProductUserEpic';

export const permissionsEpics = [
  addPermissionsToProductGroupEpic,
  addPermissionsToUserGroupEpic,
  addProductUsersEpic,
  addUsersToGroupEpic,
  createProductGroupEpic,
  createUserGroupEpic,
  deleteProductGroupEpic,
  deleteUserGroupEpic,
  editProductGroupEpic,
  editUserGroupEpic,
  fetchAllPermissionsEpic,
  fetchProductGroupEpic,
  fetchUserGroupEpic,
  removePermissionsFromProductGroupEpic,
  removePermissionsFromUserGroupEpic,
  removeProductUserEpic,
  removeUsersFromGroupEpic,
  updateProductUserEpic,
  ...toastEpics,
  ...reloadUserPermissionsEpics,
];
