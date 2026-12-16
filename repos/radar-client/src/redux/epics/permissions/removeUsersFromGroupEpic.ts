import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory, FULFILLED_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import {
  REMOVE_USERS_FROM_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_REJECTED,
  REMOVE_USERS_FROM_GROUP,
} from '../../slices/permissions';

export const REMOVE_USERS_FROM_GROUP_API: Api = {
  action: 'remove',
  controller: 'membership',
  method: 'removeusersfromgroup',
};

export const removeUsersFromGroupEpic = ajaxPostEpicFactory(
  REMOVE_USERS_FROM_GROUP_API,
  REMOVE_USERS_FROM_GROUP,
  REMOVE_USERS_FROM_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_REJECTED,
  CANCEL,
  (payload, state) => ({
    groupId: state.permissions.group?.id,
    userIds: payload.map(name => state.permissions.users.find(u => u.name === name)?.id),
  }),
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
