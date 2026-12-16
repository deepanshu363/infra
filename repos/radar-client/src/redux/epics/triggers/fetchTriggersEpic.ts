import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_TRIGGERS,
  FETCH_TRIGGERS_FULFILLED,
  FETCH_TRIGGERS_REJECTED,
} from '../../slices/triggers';

export const fetchTriggersEpic = ajaxGetEpicFactory(
  (productId: number) => `JobTriggerConfig/Triggers?productId=${productId}`,
  FETCH_TRIGGERS,
  FETCH_TRIGGERS_FULFILLED,
  FETCH_TRIGGERS_REJECTED,
  CANCEL,
  (_, state) => state.product.id,
);
