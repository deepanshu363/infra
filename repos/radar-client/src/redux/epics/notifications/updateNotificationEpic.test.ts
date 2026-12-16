import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
} from '../../slices/notifications';
import { updateNotificationEpic, UPDATE_NOTIFICATION_API } from './updateNotificationEpic';

ajaxPostEpicTester(
  { updateNotificationEpic },
  UPDATE_NOTIFICATION_API,
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
  CANCEL,
  [
    {
      state: {
        notifications: {
          notification: {
            Id: 123,
            Email: ',,  test.user@trellix.com    ,,,,test.user2@trellix.com, , ,, , , ,,,,   ',
          },
        },
        product: { id: 234 },
      },
      mapped: {
        NotificationId: 123,
        ProductId: 234,
        Email: 'test.user@trellix.com, test.user2@trellix.com',
      },
    },
  ],
);
