import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_NOTIFICATIONS,
  FETCH_NOTIFICATIONS_FULFILLED,
  FETCH_NOTIFICATIONS_REJECTED,
} from '../../slices/notifications';

export const fetchNotificationsEpic = ajaxGetEpicFactory(
  (productId: number) => `notification/subscriptions?productId=${productId}`,
  FETCH_NOTIFICATIONS,
  FETCH_NOTIFICATIONS_FULFILLED,
  FETCH_NOTIFICATIONS_REJECTED,
  CANCEL,
  (_, state) => state.product.id,
);
