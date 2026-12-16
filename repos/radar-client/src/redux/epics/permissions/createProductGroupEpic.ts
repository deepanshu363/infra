import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  CREATE_PRODUCT_GROUP,
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';

export const CREATE_PRODUCT_GROUP_API: Api = {
  action: 'create',
  controller: 'membership',
  method: 'productgroup',
};

export const createProductGroupEpic = ajaxPostEpicFactory(
  CREATE_PRODUCT_GROUP_API,
  CREATE_PRODUCT_GROUP,
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_PRODUCT_GROUP_REJECTED,
  CANCEL,
  (_, state) => state.permissions.form,
  response => Number(response.Id),
);
