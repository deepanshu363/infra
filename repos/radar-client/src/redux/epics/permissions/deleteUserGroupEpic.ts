import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory, FULFILLED_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import {
  DELETE_USER_GROUP,
  DELETE_USER_GROUP_FULFILLED,
  DELETE_USER_GROUP_REJECTED,
} from '../../slices/permissions';

export const DELETE_USER_GROUP_API: Api = {
  action: 'delete',
  controller: 'membership',
  method: 'deletegroup',
};

export const deleteUserGroupEpic = ajaxPostEpicFactory(
  DELETE_USER_GROUP_API,
  DELETE_USER_GROUP,
  DELETE_USER_GROUP_FULFILLED,
  DELETE_USER_GROUP_REJECTED,
  CANCEL,
  payload => ({ groupId: payload }),
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
