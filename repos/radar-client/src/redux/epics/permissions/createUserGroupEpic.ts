import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  CREATE_USER_GROUP,
  CREATE_USER_GROUP_FULFILLED,
  CREATE_USER_GROUP_REJECTED,
} from '../../slices/permissions';

export const CREATE_USER_GROUP_API: Api = {
  action: 'create',
  controller: 'membership',
  method: 'group',
};

export const createUserGroupEpic = ajaxPostEpicFactory(
  CREATE_USER_GROUP_API,
  CREATE_USER_GROUP,
  CREATE_USER_GROUP_FULFILLED,
  CREATE_USER_GROUP_REJECTED,
  CANCEL,
  (_, state) => state.permissions.form,
  response => Number(response.Id),
);
