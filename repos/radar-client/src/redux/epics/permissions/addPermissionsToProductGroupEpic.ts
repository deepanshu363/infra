import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory, FULFILLED_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  ADD_PERMISSIONS_TO_PRODUCT_GROUP,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_GROUP_REJECTED,
} from '../../slices/permissions';

export const ADD_PERMISSIONS_TO_PRODUCT_GROUP_API: Api = {
  action: 'add',
  controller: 'membership',
  method: 'addpermissionstoproductgroup',
};

export const addPermissionsToProductGroupEpic = ajaxPostEpicFactory(
  ADD_PERMISSIONS_TO_PRODUCT_GROUP_API,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_GROUP_REJECTED,
  CANCEL,
  (payload, state) => ({ groupId: state.permissions.group?.id, permissions: payload }),
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
