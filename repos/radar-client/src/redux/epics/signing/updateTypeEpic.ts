import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { UPDATE_TYPE, UPDATE_TYPE_FULFILLED, UPDATE_TYPE_REJECTED } from '../../slices/signing';

export const UPDATE_TYPE_API: Api = {
  action: 'update',
  controller: 'signing',
  method: 'updatetype',
};

export const updateTypeEpic = ajaxPostEpicFactory(
  UPDATE_TYPE_API,
  UPDATE_TYPE,
  UPDATE_TYPE_FULFILLED,
  UPDATE_TYPE_REJECTED,
  CANCEL,
  (_, state) => state.signing.type,
);
