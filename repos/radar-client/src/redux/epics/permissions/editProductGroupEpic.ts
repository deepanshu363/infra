import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  EDIT_PRODUCT_GROUP,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';

export const EDIT_PRODUCT_GROUP_API: Api = {
  action: 'update',
  controller: 'membership',
  method: 'editproductgroup',
};

export const editProductGroupEpic = ajaxPostEpicFactory(
  EDIT_PRODUCT_GROUP_API,
  EDIT_PRODUCT_GROUP,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_REJECTED,
  CANCEL,
  (_, state) => ({ ...state.permissions.form, groupId: state.permissions.form.id }),
);
