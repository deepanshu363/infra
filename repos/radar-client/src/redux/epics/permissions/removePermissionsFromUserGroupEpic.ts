import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory, FULFILLED_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  REMOVE_PERMISSIONS_FROM_USER_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_GROUP_REJECTED,
} from '../../slices/permissions';

export const REMOVE_PERMISSIONS_FROM_USER_GROUP_API: Api = {
  action: 'remove',
  controller: 'membership',
  method: 'removepermissionsfromgroup',
};

export const removePermissionsFromUserGroupEpic = ajaxPostEpicFactory(
  REMOVE_PERMISSIONS_FROM_USER_GROUP_API,
  REMOVE_PERMISSIONS_FROM_USER_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_GROUP_REJECTED,
  CANCEL,
  (payload, state) => ({ groupId: state.permissions.group?.id, permissions: payload }),
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
