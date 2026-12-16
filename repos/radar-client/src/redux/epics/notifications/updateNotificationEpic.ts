import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
} from '../../slices/notifications';
import { normalizeEmails } from '../../slices/notifications/helpers';

export const UPDATE_NOTIFICATION_API: Api = {
  action: 'update',
  controller: 'notification',
  method: 'subscription',
};

export const updateNotificationEpic = ajaxPostEpicFactory(
  UPDATE_NOTIFICATION_API,
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
  CANCEL,
  (_, state) => ({
    NotificationId: Number(state.notifications.notification?.Id),
    ProductId: state.product.id,
    Email: normalizeEmails(state.notifications.notification?.Email ?? null),
  }),
);
