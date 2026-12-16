import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory, FULFILLED_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import {
  ADD_USERS_TO_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP_REJECTED,
  ADD_USERS_TO_GROUP,
} from '../../slices/permissions';

export const ADD_USERS_TO_GROUP_API: Api = {
  action: 'add',
  controller: 'membership',
  method: 'adduserstogroup',
};

export const addUsersToGroupEpic = ajaxPostEpicFactory(
  ADD_USERS_TO_GROUP_API,
  ADD_USERS_TO_GROUP,
  ADD_USERS_TO_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP_REJECTED,
  CANCEL,
  (payload, state) => ({
    groupId: state.permissions.group?.id,
    userIds: payload.map(name => state.permissions.users.find(u => u.name === name)?.id),
  }),
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
