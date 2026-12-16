import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  EDIT_USER_GROUP,
  EDIT_USER_GROUP_FULFILLED,
  EDIT_USER_GROUP_REJECTED,
} from '../../slices/permissions';

export const EDIT_USER_GROUP_API: Api = {
  action: 'update',
  controller: 'membership',
  method: 'editgroup',
};

export const editUserGroupEpic = ajaxPostEpicFactory(
  EDIT_USER_GROUP_API,
  EDIT_USER_GROUP,
  EDIT_USER_GROUP_FULFILLED,
  EDIT_USER_GROUP_REJECTED,
  CANCEL,
  (_, state) => ({ ...state.permissions.form, groupId: state.permissions.form.id }),
);
